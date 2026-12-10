package br.ufrn.imd.sepa.sessionrecord;

import br.ufrn.imd.sepa.entity.EventoProntuario;
import br.ufrn.imd.sepa.entity.LinhaFicha;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.Prontuario;
import br.ufrn.imd.sepa.entity.SessaoFicha;
import br.ufrn.imd.sepa.entity.Vinculo;
import br.ufrn.imd.sepa.enums.AcaoEventoProntuario;
import br.ufrn.imd.sepa.enums.StatusProntuario;
import br.ufrn.imd.sepa.monthlyform.ReferenceMonth;
import br.ufrn.imd.sepa.repository.ProntuarioRepository;
import br.ufrn.imd.sepa.repository.SessaoFichaRepository;
import br.ufrn.imd.sepa.sessionrecord.dto.CreateSessionRecordRequest;
import br.ufrn.imd.sepa.sessionrecord.dto.MySessionRecordsResponse;
import br.ufrn.imd.sepa.sessionrecord.dto.ReturnSessionRecordRequest;
import br.ufrn.imd.sepa.sessionrecord.dto.SessionRecordResponse;
import br.ufrn.imd.sepa.sessionrecord.dto.UpdateSessionRecordRequest;
import br.ufrn.imd.sepa.sessionrecord.dto.ValidateSessionRecordRequest;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Prontuário por sessão (D04). O texto é sigiloso: só quem atendeu (dono do vínculo da ficha) e o supervisor daquele
 * vínculo leem, e o rascunho só quem atendeu. Para os demais, o prontuário "não existe" (404).
 *
 * <p>Ciclo: rascunho → enviado (aguardando supervisor) → devolvido com comentário → reenviado → validado.
 * O mapeamento para DTO acontece dentro da transação (open-in-view está desligado).
 */
@Service
public class SessionRecordService {

    /** Mínimo de texto para enviar ao supervisor (o rascunho só não pode ficar vazio). */
    public static final int MIN_TEXT_TO_SUBMIT = 30;

    private static final DateTimeFormatter DAY_MONTH = DateTimeFormatter.ofPattern("dd/MM");

    private static final Set<StatusProntuario> EDITABLE = EnumSet.of(StatusProntuario.RASCUNHO, StatusProntuario.DEVOLVIDO);

    private final ProntuarioRepository records;
    private final SessaoFichaRepository sessions;
    private final Clock clock;

    public SessionRecordService(ProntuarioRepository records, SessaoFichaRepository sessions, Clock clock) {
        this.records = records;
        this.sessions = sessions;
        this.clock = clock;
    }

    // ---------- quem atendeu ----------

    @Transactional(readOnly = true)
    public MySessionRecordsResponse mine(Pessoa practitioner) {
        List<SessionRecordResponse> mine = records.findBySessaoLinhaFichaFichaVinculoPessoaIdOrderBySessaoDataDesc(practitioner.getId())
                .stream()
                .map(SessionRecordService::toResponse)
                .toList();
        List<MySessionRecordsResponse.SessionWithoutRecord> without = sessions.semProntuario(practitioner.getId(), today()).stream()
                .map(session -> {
                    LinhaFicha row = session.getLinhaFicha();
                    return new MySessionRecordsResponse.SessionWithoutRecord(session.getId(), session.getData(),
                            row.getUsuario().getId(), row.getUsuario().getPessoa().getNome(), row.getModalidade().getTipo(),
                            supervisorName(row.getFicha().getVinculo()));
                })
                .toList();
        return new MySessionRecordsResponse(mine, without);
    }

    @Transactional(readOnly = true)
    public SessionRecordResponse getOwn(Pessoa practitioner, UUID id) {
        return toResponse(own(practitioner, id));
    }

    @Transactional
    public SessionRecordResponse create(Pessoa practitioner, CreateSessionRecordRequest request) {
        SessaoFicha session = sessions.findById(request.sessionId())
                .filter(s -> isOwner(practitioner, s))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sessão não encontrada."));
        if (session.getProntuario() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Esta sessão já tem prontuário.");
        }
        if (session.getData().isAfter(today())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A sessão ainda não aconteceu.");
        }
        if (request.submit()) {
            checkSessionMonth(session);
        }
        String text = checkText(request.text(), request.submit());
        if (request.submit()) {
            checkHasSupervisor(session);
        }

        Prontuario record = new Prontuario();
        record.setSessao(session);
        record.setTexto(text);
        record.setEventos(new ArrayList<>());
        LocalDateTime now = now();
        record.setCriadoEm(now);
        record.setAtualizadoEm(now);
        if (request.submit()) {
            record.setStatus(StatusProntuario.AGUARDANDO_SUPERVISOR);
            addEvent(record, practitioner, AcaoEventoProntuario.ENVIADO, null);
        } else {
            record.setStatus(StatusProntuario.RASCUNHO);
            addEvent(record, practitioner, AcaoEventoProntuario.CRIADO, null);
        }
        session.setProntuario(record);
        return toResponse(records.saveAndFlush(record));
    }

    /** Salva o texto (rascunho ou correção) e, com {@code submit}, envia ou reenvia ao supervisor. */
    @Transactional
    public SessionRecordResponse update(Pessoa practitioner, UUID id, UpdateSessionRecordRequest request) {
        Prontuario record = own(practitioner, id);
        if (!EDITABLE.contains(record.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este prontuário já foi enviado e não pode mais ser alterado.");
        }
        if (request.submit()) {
            checkSessionMonth(record.getSessao());
        }
        record.setTexto(checkText(request.text(), request.submit()));
        record.setAtualizadoEm(now());
        if (request.submit()) {
            checkHasSupervisor(record.getSessao());
            boolean resubmission = record.getStatus() == StatusProntuario.DEVOLVIDO;
            record.setStatus(StatusProntuario.AGUARDANDO_SUPERVISOR);
            addEvent(record, practitioner, resubmission ? AcaoEventoProntuario.REENVIADO : AcaoEventoProntuario.ENVIADO,
                    resubmission ? blankToNull(request.reply()) : null);
        }
        return toResponse(records.saveAndFlush(record));
    }

    /**
     * Envia vários rascunhos de uma vez (tudo ou nada). Se algum não puder ir (texto curto, vínculo sem supervisor, já
     * enviado), nenhum vai, e a mensagem diz quais datas corrigir.
     */
    @Transactional
    public List<SessionRecordResponse> submitDrafts(Pessoa practitioner, List<UUID> ids) {
        List<Prontuario> drafts = ids.stream().distinct().map(id -> own(practitioner, id)).toList();
        List<String> notDraft = new ArrayList<>();
        List<String> tooShort = new ArrayList<>();
        List<String> noSupervisor = new ArrayList<>();
        for (Prontuario record : drafts) {
            String label = label(record.getSessao());
            if (record.getStatus() != StatusProntuario.RASCUNHO) {
                notDraft.add(label);
            } else if (!isSessionInReferenceMonth(record.getSessao())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "A data da sessão não pertence ao mês de referência da ficha. Corrija a data antes de enviar o prontuário.");
            } else if (record.getTexto() == null || record.getTexto().strip().length() < MIN_TEXT_TO_SUBMIT) {
                tooShort.add(label);
            } else if (linkOf(record.getSessao()).getSupervisor() == null) {
                noSupervisor.add(label);
            }
        }
        if (!notDraft.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Já não estão em rascunho: " + String.join("; ", notDraft) + ".");
        }
        List<String> problems = new ArrayList<>();
        if (!tooShort.isEmpty()) {
            problems.add("Texto com menos de " + MIN_TEXT_TO_SUBMIT + " caracteres: " + String.join("; ", tooShort)
                    + ". Abra esses rascunhos e complete as anotações.");
        }
        if (!noSupervisor.isEmpty()) {
            problems.add("Vínculo sem supervisor para conferir: " + String.join("; ", noSupervisor) + ".");
        }
        if (!problems.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nenhum prontuário foi enviado. " + String.join(" ", problems));
        }
        LocalDateTime now = now();
        for (Prontuario record : drafts) {
            record.setStatus(StatusProntuario.AGUARDANDO_SUPERVISOR);
            record.setAtualizadoEm(now);
            addEvent(record, practitioner, AcaoEventoProntuario.ENVIADO, null);
        }
        return records.saveAllAndFlush(drafts).stream().map(SessionRecordService::toResponse).toList();
    }

    /** Para mensagens: "Maria Souza, 10/11". */
    private static String label(SessaoFicha session) {
        return session.getLinhaFicha().getUsuario().getPessoa().getNome() + ", "
                + session.getData().format(DAY_MONTH);
    }

    // ---------- supervisor ----------

    /** Rascunhos não aparecem: o aluno ainda não enviou. */
    @Transactional(readOnly = true)
    public List<SessionRecordResponse> supervised(Pessoa supervisor) {
        return records.findBySessaoLinhaFichaFichaVinculoSupervisorIdAndStatusNotOrderBySessaoDataDesc(supervisor.getId(),
                        StatusProntuario.RASCUNHO)
                .stream()
                .map(SessionRecordService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public SessionRecordResponse getSupervised(Pessoa supervisor, UUID id) {
        return toResponse(supervisedRecord(supervisor, id));
    }

    @Transactional
    public SessionRecordResponse validate(Pessoa supervisor, UUID id, ValidateSessionRecordRequest request) {
        Prontuario record = awaitingReview(supervisor, id);
        record.setStatus(StatusProntuario.VALIDADO);
        record.setAtualizadoEm(now());
        addEvent(record, supervisor, AcaoEventoProntuario.VALIDADO, request == null ? null : blankToNull(request.comment()));
        return toResponse(records.saveAndFlush(record));
    }

    @Transactional
    public SessionRecordResponse returnForCorrection(Pessoa supervisor, UUID id, ReturnSessionRecordRequest request) {
        Prontuario record = awaitingReview(supervisor, id);
        record.setStatus(StatusProntuario.DEVOLVIDO);
        record.setAtualizadoEm(now());
        addEvent(record, supervisor, AcaoEventoProntuario.DEVOLVIDO, request.comment().strip());
        return toResponse(records.saveAndFlush(record));
    }

    // ---------- regras de acesso ----------

    private static boolean isOwner(Pessoa person, SessaoFicha session) {
        return linkOf(session).getPessoa().getId().equals(person.getId());
    }

    /** Prontuário de outra pessoa responde 404: nem confirma que existe. */
    private Prontuario own(Pessoa practitioner, UUID id) {
        return records.findById(id)
                .filter(record -> isOwner(practitioner, record.getSessao()))
                .orElseThrow(SessionRecordService::notFound);
    }

    /** Só o supervisor do vínculo daquela ficha (quem tem duplo vínculo tem dois); rascunho fica de fora. */
    private Prontuario supervisedRecord(Pessoa supervisor, UUID id) {
        return records.findById(id)
                .filter(record -> record.getStatus() != StatusProntuario.RASCUNHO)
                .filter(record -> {
                    Pessoa linkSupervisor = linkOf(record.getSessao()).getSupervisor();
                    return linkSupervisor != null && linkSupervisor.getId().equals(supervisor.getId());
                })
                .orElseThrow(SessionRecordService::notFound);
    }

    private Prontuario awaitingReview(Pessoa supervisor, UUID id) {
        Prontuario record = supervisedRecord(supervisor, id);
        if (record.getStatus() != StatusProntuario.AGUARDANDO_SUPERVISOR) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este prontuário não está aguardando conferência.");
        }
        return record;
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Prontuário não encontrado.");
    }

    // ---------- auxiliares ----------

    private static String checkText(String text, boolean submit) {
        String trimmed = text == null ? "" : text.strip();
        if (trimmed.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escreva as anotações da sessão.");
        }
        if (submit && trimmed.length() < MIN_TEXT_TO_SUBMIT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Escreva as anotações da sessão (mínimo de " + MIN_TEXT_TO_SUBMIT + " caracteres) para enviar.");
        }
        return trimmed;
    }

    private static void checkHasSupervisor(SessaoFicha session) {
        if (linkOf(session).getSupervisor() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Este vínculo não tem supervisor para conferir o prontuário.");
        }
    }

    private static void checkSessionMonth(SessaoFicha session) {
        if (!isSessionInReferenceMonth(session)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A data da sessão não pertence ao mês de referência da ficha. Corrija a data antes de enviar o prontuário.");
        }
    }

    private static boolean isSessionInReferenceMonth(SessaoFicha session) {
        YearMonth reference = YearMonth.from(session.getLinhaFicha().getFicha().getReferencia());
        return ReferenceMonth.contains(reference, session.getData());
    }

    private void addEvent(Prontuario record, Pessoa author, AcaoEventoProntuario action, String comment) {
        EventoProntuario event = new EventoProntuario();
        event.setProntuario(record);
        event.setAutor(author);
        event.setAcao(action);
        event.setComentario(comment);
        event.setOcorridoEm(now());
        event.setSequencia(record.getEventos().size());
        record.getEventos().add(event);
    }

    private static Vinculo linkOf(SessaoFicha session) {
        return session.getLinhaFicha().getFicha().getVinculo();
    }

    private static String supervisorName(Vinculo link) {
        return link.getSupervisor() == null ? null : link.getSupervisor().getNome();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private static SessionRecordResponse toResponse(Prontuario record) {
        SessaoFicha session = record.getSessao();
        LinhaFicha row = session.getLinhaFicha();
        Vinculo link = linkOf(session);
        return new SessionRecordResponse(
                record.getId(),
                session.getId(),
                session.getData(),
                row.getUsuario().getId(),
                row.getUsuario().getPessoa().getNome(),
                row.getModalidade().getTipo(),
                link.getPessoa().getNome(),
                supervisorName(link),
                record.getStatus(),
                record.getTexto(),
                record.getEventos().stream()
                        .map(event -> new SessionRecordResponse.Event(event.getAcao(), event.getAutor().getNome(),
                                event.getComentario(), event.getOcorridoEm()))
                        .toList());
    }
}
