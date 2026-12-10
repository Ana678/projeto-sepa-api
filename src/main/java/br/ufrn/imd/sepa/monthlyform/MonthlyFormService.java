package br.ufrn.imd.sepa.monthlyform;

import br.ufrn.imd.sepa.entity.EventoFicha;
import br.ufrn.imd.sepa.entity.FichaMensal;
import br.ufrn.imd.sepa.entity.LinhaFicha;
import br.ufrn.imd.sepa.entity.Modalidade;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.SessaoFicha;
import br.ufrn.imd.sepa.entity.UsuarioAtendido;
import br.ufrn.imd.sepa.entity.Vinculo;
import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import br.ufrn.imd.sepa.enums.SituacaoMes;
import br.ufrn.imd.sepa.enums.StatusFicha;
import br.ufrn.imd.sepa.enums.StatusProntuario;
import br.ufrn.imd.sepa.enums.TipoEventoFicha;
import br.ufrn.imd.sepa.monthlyform.dto.MonthlyFormResponse;
import br.ufrn.imd.sepa.monthlyform.dto.MyMonthlyFormsResponse;
import br.ufrn.imd.sepa.monthlyform.dto.SaveMonthlyFormRequest;
import br.ufrn.imd.sepa.repository.EventoFichaRepository;
import br.ufrn.imd.sepa.repository.FichaMensalRepository;
import br.ufrn.imd.sepa.repository.ModalidadeRepository;
import br.ufrn.imd.sepa.repository.UsuarioAtendidoRepository;
import br.ufrn.imd.sepa.repository.VinculoRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** O mapeamento para DTO acontece dentro da transação (open-in-view está desligado). */
@Service
public class MonthlyFormService {

    private static final Set<StatusFicha> EDITABLE = EnumSet.of(StatusFicha.RASCUNHO, StatusFicha.DEVOLVIDA);

    private final FichaMensalRepository forms;
    private final VinculoRepository links;
    private final UsuarioAtendidoRepository serviceUsers;
    private final ModalidadeRepository modalities;
    private final EventoFichaRepository events;
    private final Clock clock;
    private final YearMonth formsSince;
    private final boolean requireSessionRecords;

    public MonthlyFormService(FichaMensalRepository forms, VinculoRepository links, UsuarioAtendidoRepository serviceUsers,
            ModalidadeRepository modalities, EventoFichaRepository events, Clock clock,
            @Value("${sepa.monthly-form.require-session-records:true}") boolean requireSessionRecords,
            @Value("${sepa.nada-consta.fichas-desde:2026-11}") String formsSince) {
        this.forms = forms;
        this.links = links;
        this.serviceUsers = serviceUsers;
        this.modalities = modalities;
        this.events = events;
        this.clock = clock;
        this.requireSessionRecords = requireSessionRecords;
        this.formsSince = ReferenceMonth.parse(formsSince);
    }

    @Transactional(readOnly = true)
    public MyMonthlyFormsResponse me(Pessoa person) {
        YearMonth current = currentReference();
        List<FichaMensal> all = forms.findByVinculoPessoaIdOrderByReferenciaDesc(person.getId());

        List<MyMonthlyFormsResponse.Link> myLinks = links.findByPessoaIdOrderByDataInicioAsc(person.getId()).stream()
                .map(link -> {
                    boolean active = activeIn(link, current);
                    return new MyMonthlyFormsResponse.Link(
                            link.getId(),
                            link.getTipo(),
                            link.getProjeto(),
                            link.getSupervisor() == null ? null : link.getSupervisor().getNome(),
                            active,
                            !active ? null : all.stream()
                                    .filter(f -> f.getVinculo().getId().equals(link.getId()) && YearMonth.from(f.getReferencia()).equals(current))
                                    .findFirst()
                                    .map(this::toSummary)
                                    .orElse(null));
                })
                // ordenação estável: entre os ativos (e entre os inativos) continua a ordem de início
                .sorted(Comparator.comparing(MyMonthlyFormsResponse.Link::active).reversed())
                .toList();

        return new MyMonthlyFormsResponse(ReferenceMonth.format(current), ReferenceMonth.deadline(current), myLinks,
                all.stream().map(this::toSummary).toList(), missingForms(person, all, current));
    }

    /**
     * Meses passados de cada vínculo sem ficha nenhuma, do mais antigo ao mais recente. Começa no início do vínculo, mas nunca
     * antes de {@code sepa.nada-consta.fichas-desde}: os meses anteriores ficaram nas planilhas. O mês corrente fica de fora
     * (ele vem em {@code currentForm}).
     */
    private List<MyMonthlyFormsResponse.MissingForm> missingForms(Pessoa person, List<FichaMensal> all, YearMonth current) {
        Set<String> existing = all.stream()
                .map(f -> f.getVinculo().getId() + "/" + YearMonth.from(f.getReferencia()))
                .collect(Collectors.toSet());
        List<MyMonthlyFormsResponse.MissingForm> missing = new ArrayList<>();
        for (Vinculo link : links.findByPessoaIdOrderByDataInicioAsc(person.getId())) {
            YearMonth start = YearMonth.from(link.getDataInicio());
            if (start.isBefore(formsSince)) {
                start = formsSince;
            }
            YearMonth end = current.minusMonths(1);
            if (link.getDataFim() != null && YearMonth.from(link.getDataFim()).isBefore(end)) {
                end = YearMonth.from(link.getDataFim());
            }
            for (YearMonth month = start; !month.isAfter(end); month = month.plusMonths(1)) {
                if (!existing.contains(link.getId() + "/" + month)) {
                    missing.add(new MyMonthlyFormsResponse.MissingForm(link.getId(), ReferenceMonth.format(month),
                            ReferenceMonth.deadline(month)));
                }
            }
        }
        missing.sort(Comparator.comparing(MyMonthlyFormsResponse.MissingForm::reference));
        return missing;
    }

    @Transactional(readOnly = true)
    public MonthlyFormResponse get(Pessoa person, UUID linkId, YearMonth reference) {
        Vinculo link = ownedLink(person, linkId);
        checkNotFuture(reference);
        checkLinkActive(link, reference);
        return forms.findByVinculoIdAndReferencia(link.getId(), ReferenceMonth.firstDay(reference))
                .map(this::toResponse)
                .orElseGet(() -> emptyDraft(link, reference));
    }

    @Transactional
    public MonthlyFormResponse save(Pessoa person, UUID linkId, YearMonth reference, SaveMonthlyFormRequest request) {
        Vinculo link = ownedLink(person, linkId);
        checkNotFuture(reference);
        checkLinkActive(link, reference);

        FichaMensal form = forms.findByVinculoIdAndReferencia(link.getId(), ReferenceMonth.firstDay(reference)).orElseGet(() -> {
            FichaMensal created = new FichaMensal();
            created.setVinculo(link);
            created.setReferencia(ReferenceMonth.firstDay(reference));
            created.setStatus(StatusFicha.RASCUNHO);
            created.setLinhas(new ArrayList<>());
            return created;
        });
        checkEditable(form);
        rejectDuplicateDates(request);

        form.setJustificativaSemAtendimento(request.noSessions() ? Objects.requireNonNullElse(request.noSessionsReason(), "") : null);
        mergeRows(form, request.rows());
        return toResponse(forms.saveAndFlush(form));
    }

    @Transactional
    public MonthlyFormResponse submit(Pessoa person, UUID formId) {
        FichaMensal form = forms.findById(formId)
                .filter(f -> f.getVinculo().getPessoa().getId().equals(person.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ficha não encontrada."));
        checkEditable(form);

        List<ValidationError> errors = MonthlyFormValidator.validate(toDraft(form), requireSessionRecords, sessionRecordsOf(form));
        if (!errors.isEmpty()) {
            throw new ValidationFailedException(errors);
        }

        boolean resubmission = form.getStatus() == StatusFicha.DEVOLVIDA;
        form.setStatus(StatusFicha.AGUARDANDO_SUPERVISOR);
        form.setEnviadaEm(LocalDateTime.now(clock));

        EventoFicha event = new EventoFicha();
        event.setFicha(form);
        event.setAutor(person);
        event.setTipo(resubmission ? TipoEventoFicha.REENVIADA : TipoEventoFicha.ENVIADA);
        event.setOcorridoEm(LocalDateTime.now(clock));
        events.save(event);

        return toResponse(forms.saveAndFlush(form));
    }


    private YearMonth currentReference() {
        return ReferenceMonth.current(LocalDate.now(clock));
    }

    /** Vínculo de outra pessoa responde 404: nem confirma que existe. */
    private Vinculo ownedLink(Pessoa person, UUID linkId) {
        return links.findById(linkId)
                .filter(link -> link.getPessoa().getId().equals(person.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vínculo não encontrado."));
    }

    private void checkNotFuture(YearMonth reference) {
        if (reference.isAfter(currentReference())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ainda não é possível preencher a ficha deste mês.");
        }
    }

    /** Vínculo no período de um mês é o que pode ter ficha daquele mês (mesma regra da fila do supervisor). */
    public static boolean activeIn(Vinculo link, YearMonth month) {
        return ReferenceMonth.overlaps(month, link.getDataInicio(), link.getDataFim());
    }

    private static void checkLinkActive(Vinculo link, YearMonth reference) {
        if (!activeIn(link, reference)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Este vínculo não estava ativo em " + ReferenceMonth.label(reference) + ".");
        }
    }

    private static void checkEditable(FichaMensal form) {
        if (!EDITABLE.contains(form.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Esta ficha já foi enviada e não pode mais ser alterada.");
        }
    }

    private static void rejectDuplicateDates(SaveMonthlyFormRequest request) {
        List<ValidationError> errors = new ArrayList<>();
        for (SaveMonthlyFormRequest.Row row : request.rows()) {
            List<LocalDate> dates = row.dates() == null ? List.of() : row.dates();
            if (new HashSet<>(dates).size() != dates.size()) {
                errors.add(new ValidationError(row.id(), "DUPLICATE_DATE", "Data repetida nesta linha."));
            }
        }
        if (!errors.isEmpty()) {
            throw new ValidationFailedException(errors);
        }
    }

    /** Atualiza linhas pelo id e sessões pela data em vez de recriar: a sessão vai ter prontuário, que precisa sobreviver ao salvar o rascunho. */
    private void mergeRows(FichaMensal form, List<SaveMonthlyFormRequest.Row> incoming) {
        Map<String, LinhaFicha> existing = form.getLinhas().stream()
                .collect(Collectors.toMap(row -> row.getId().toString(), Function.identity()));
        Map<ModalidadeTipo, Modalidade> modalityByType = modalities.findAll().stream()
                .collect(Collectors.toMap(Modalidade::getTipo, Function.identity()));
        protectSentRecords(existing, incoming);

        List<LinhaFicha> kept = new ArrayList<>();
        for (SaveMonthlyFormRequest.Row data : incoming) {
            LinhaFicha row = data.id() == null ? null : existing.get(data.id());
            if (row == null) {
                row = new LinhaFicha();
                row.setFicha(form);
                row.setSessoes(new ArrayList<>());
            }
            UsuarioAtendido serviceUser = serviceUsers.findById(data.serviceUserId())
                    .orElseThrow(() -> new ValidationFailedException(
                            List.of(new ValidationError(data.id(), "UNKNOWN_SERVICE_USER", "Usuário atendido não encontrado."))));
            Modalidade modality = Optional.ofNullable(modalityByType.get(data.modality()))
                    .orElseThrow(() -> new ValidationFailedException(
                            List.of(new ValidationError(data.id(), "UNKNOWN_MODALITY", "Modalidade não cadastrada."))));

            row.setUsuario(serviceUser);
            row.setModalidade(modality);
            row.setSituacao(Objects.requireNonNullElse(data.status(), SituacaoMes.SEGUE_EM_ATENDIMENTO));
            row.setObservacao(data.note());
            mergeSessions(row, data.dates() == null ? List.of() : data.dates());
            kept.add(row);
        }

        form.getLinhas().retainAll(kept);
        for (LinhaFicha row : kept) {
            if (!form.getLinhas().contains(row)) {
                form.getLinhas().add(row);
            }
        }
    }

    /**
     * Apagar a sessão apaga o prontuário dela. O que já foi enviado ao supervisor não pode sumir assim: a ficha recusa
     * retirar a data, retirar o usuário ou trocar usuário/modalidade da linha. Rascunho pode (a tela avisa antes).
     * Trocar usuário/modalidade com qualquer prontuário também é recusado, para o texto não mudar de dono.
     */
    private static void protectSentRecords(Map<String, LinhaFicha> existing, List<SaveMonthlyFormRequest.Row> incoming) {
        Map<String, SaveMonthlyFormRequest.Row> incomingById = incoming.stream()
                .filter(row -> row.id() != null)
                .collect(Collectors.toMap(SaveMonthlyFormRequest.Row::id, Function.identity(), (a, b) -> a));
        List<ValidationError> errors = new ArrayList<>();
        for (Map.Entry<String, LinhaFicha> entry : existing.entrySet()) {
            LinhaFicha row = entry.getValue();
            SaveMonthlyFormRequest.Row data = incomingById.get(entry.getKey());
            List<SessaoFicha> withRecord = row.getSessoes().stream().filter(s -> s.getProntuario() != null).toList();
            List<LocalDate> sent = withRecord.stream()
                    .filter(s -> s.getProntuario().getStatus() != StatusProntuario.RASCUNHO)
                    .map(SessaoFicha::getData)
                    .sorted()
                    .toList();
            if (data == null) {
                if (!sent.isEmpty()) {
                    errors.add(new ValidationError(entry.getKey(), "SESSION_HAS_RECORD",
                            "Não dá para retirar " + row.getUsuario().getPessoa().getNome() + ": as sessões de " + days(sent)
                                    + " têm prontuário enviado ao supervisor."));
                }
                continue;
            }
            boolean changesOwner = !row.getUsuario().getId().equals(data.serviceUserId())
                    || row.getModalidade().getTipo() != data.modality();
            if (changesOwner && !withRecord.isEmpty()) {
                errors.add(new ValidationError(entry.getKey(), "SESSION_HAS_RECORD",
                        "Esta linha já tem prontuários: não dá para trocar o usuário ou a modalidade."));
                continue;
            }
            Set<LocalDate> wanted = new HashSet<>(data.dates() == null ? List.of() : data.dates());
            List<LocalDate> removedSent = sent.stream().filter(date -> !wanted.contains(date)).toList();
            if (!removedSent.isEmpty()) {
                errors.add(new ValidationError(entry.getKey(), "SESSION_HAS_RECORD",
                        "Não dá para retirar " + days(removedSent) + ": o prontuário já foi enviado ao supervisor."));
            }
        }
        if (!errors.isEmpty()) {
            throw new ValidationFailedException(errors);
        }
    }

    private static String days(List<LocalDate> dates) {
        return dates.stream()
                .map(d -> String.format("%02d/%02d", d.getDayOfMonth(), d.getMonthValue()))
                .collect(Collectors.joining(", "));
    }

    private static void mergeSessions(LinhaFicha row, List<LocalDate> dates) {
        Set<LocalDate> wanted = new HashSet<>(dates);
        row.getSessoes().removeIf(session -> !wanted.contains(session.getData()));
        Set<LocalDate> present = row.getSessoes().stream().map(SessaoFicha::getData).collect(Collectors.toSet());
        for (LocalDate date : new TreeSet<>(wanted)) {
            if (!present.contains(date)) {
                SessaoFicha session = new SessaoFicha();
                session.setLinhaFicha(row);
                session.setData(date);
                row.getSessoes().add(session);
            }
        }
    }

    private static MonthlyFormValidator.SessionRecordLookup sessionRecordsOf(FichaMensal form) {
        return (serviceUserId, date) -> form.getLinhas().stream()
                .filter(row -> row.getUsuario().getId().equals(serviceUserId))
                .flatMap(row -> row.getSessoes().stream())
                .filter(session -> session.getData().equals(date) && session.getProntuario() != null)
                .map(session -> session.getProntuario().getStatus())
                .findFirst()
                .map(StatusProntuario.class::cast);
    }


    private static MonthlyFormDraft toDraft(FichaMensal form) {
        String reason = form.getJustificativaSemAtendimento();
        return new MonthlyFormDraft(
                YearMonth.from(form.getReferencia()),
                reason != null,
                reason,
                form.getLinhas().stream()
                        .map(row -> new MonthlyFormDraft.Row(
                                row.getId().toString(),
                                row.getUsuario().getId(),
                                row.getModalidade().getTipo(),
                                row.getSituacao(),
                                row.getObservacao(),
                                row.getSessoes().stream().map(SessaoFicha::getData).sorted().toList()))
                        .toList());
    }

    /** Visão de quem atendeu; chamar dentro de uma transação. */
    public MonthlyFormResponse toResponse(FichaMensal form) {
        return toResponse(form, false);
    }

    /** Visão do supervisor: prontuário em rascunho aparece como "sem prontuário" (rascunho só quem atendeu vê). */
    public MonthlyFormResponse toSupervisorResponse(FichaMensal form) {
        return toResponse(form, true);
    }

    private static MonthlyFormResponse.Session toSession(SessaoFicha session, boolean hideDrafts) {
        var record = session.getProntuario();
        if (record == null || (hideDrafts && record.getStatus() == StatusProntuario.RASCUNHO)) {
            return new MonthlyFormResponse.Session(session.getId(), session.getData(), null, null);
        }
        return new MonthlyFormResponse.Session(session.getId(), session.getData(), record.getId(), record.getStatus());
    }

    private MonthlyFormResponse toResponse(FichaMensal form, boolean hideDrafts) {
        YearMonth reference = YearMonth.from(form.getReferencia());
        String reason = form.getJustificativaSemAtendimento();
        List<MonthlyFormResponse.Row> rows = form.getLinhas().stream()
                .sorted(Comparator.comparing((LinhaFicha row) -> row.getModalidade().getTipo())
                        .thenComparing(row -> row.getUsuario().getPessoa().getNome()))
                .map(row -> new MonthlyFormResponse.Row(
                        row.getId(),
                        row.getUsuario().getId(),
                        row.getUsuario().getPessoa().getNome(),
                        row.getModalidade().getTipo(),
                        row.getSituacao(),
                        row.getObservacao(),
                        row.getSessoes().stream().map(SessaoFicha::getData).sorted().toList(),
                        row.getSessoes().stream()
                                .sorted(Comparator.comparing(SessaoFicha::getData))
                                .map(session -> toSession(session, hideDrafts))
                                .toList()))
                .toList();
        return new MonthlyFormResponse(form.getId(), form.getVinculo().getId(), ReferenceMonth.format(reference), form.getStatus(),
                form.getEnviadaEm(), ReferenceMonth.deadline(reference), EDITABLE.contains(form.getStatus()), reason != null, reason,
                returnReason(form), rows);
    }

    private static MonthlyFormResponse emptyDraft(Vinculo link, YearMonth reference) {
        return new MonthlyFormResponse(null, link.getId(), ReferenceMonth.format(reference), StatusFicha.RASCUNHO, null,
                ReferenceMonth.deadline(reference), true, false, null, null, List.of());
    }

    private MyMonthlyFormsResponse.FormSummary toSummary(FichaMensal form) {
        int sessions = form.getLinhas().stream().mapToInt(row -> row.getSessoes().size()).sum();
        return new MyMonthlyFormsResponse.FormSummary(form.getId(), form.getVinculo().getId(),
                ReferenceMonth.format(YearMonth.from(form.getReferencia())), form.getStatus(), form.getEnviadaEm(), sessions,
                returnReason(form));
    }

    private String returnReason(FichaMensal form) {
        if (form.getId() == null || form.getStatus() != StatusFicha.DEVOLVIDA) {
            return null;
        }
        return events.findFirstByFichaIdAndTipoOrderByOcorridoEmDesc(form.getId(), TipoEventoFicha.DEVOLVIDA)
                .map(EventoFicha::getDescricao)
                .orElse(null);
    }
}
