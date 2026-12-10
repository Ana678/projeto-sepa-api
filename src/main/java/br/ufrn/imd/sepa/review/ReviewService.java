package br.ufrn.imd.sepa.review;

import br.ufrn.imd.sepa.entity.EventoFicha;
import br.ufrn.imd.sepa.entity.EventoProntuario;
import br.ufrn.imd.sepa.entity.ExcecaoSupervisor;
import br.ufrn.imd.sepa.entity.FichaMensal;
import br.ufrn.imd.sepa.entity.LinhaFicha;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.Prontuario;
import br.ufrn.imd.sepa.entity.SessaoFicha;
import br.ufrn.imd.sepa.entity.Vinculo;
import br.ufrn.imd.sepa.enums.AcaoEventoProntuario;
import br.ufrn.imd.sepa.enums.StatusFicha;
import br.ufrn.imd.sepa.enums.StatusProntuario;
import br.ufrn.imd.sepa.enums.TipoEventoFicha;
import br.ufrn.imd.sepa.monthlyform.MonthlyFormService;
import br.ufrn.imd.sepa.monthlyform.ReferenceMonth;
import br.ufrn.imd.sepa.repository.EventoFichaRepository;
import br.ufrn.imd.sepa.repository.ExcecaoSupervisorRepository;
import br.ufrn.imd.sepa.repository.FichaMensalRepository;
import br.ufrn.imd.sepa.repository.VinculoRepository;
import br.ufrn.imd.sepa.review.dto.ReturnFormRequest;
import br.ufrn.imd.sepa.review.dto.ReviewFormResponse;
import br.ufrn.imd.sepa.review.dto.ReviewQueueResponse;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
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
public class ReviewService {

    private final FichaMensalRepository forms;
    private final VinculoRepository links;
    private final EventoFichaRepository events;
    private final ExcecaoSupervisorRepository exceptions;
    private final MonthlyFormService monthlyForms;
    private final Clock clock;
    private final boolean requireSessionRecords;

    private static final DateTimeFormatter DAY_MONTH = DateTimeFormatter.ofPattern("dd/MM");

    public ReviewService(FichaMensalRepository forms, VinculoRepository links, EventoFichaRepository events,
            ExcecaoSupervisorRepository exceptions, MonthlyFormService monthlyForms, Clock clock,
            @Value("${sepa.monthly-form.require-session-records:true}") boolean requireSessionRecords) {
        this.forms = forms;
        this.links = links;
        this.events = events;
        this.exceptions = exceptions;
        this.monthlyForms = monthlyForms;
        this.clock = clock;
        this.requireSessionRecords = requireSessionRecords;
    }

    @Transactional(readOnly = true)
    public ReviewQueueResponse queue(Pessoa supervisor) {
        LocalDate today = LocalDate.now(clock);
        YearMonth current = ReferenceMonth.current(today);

        List<ReviewQueueResponse.PendingForm> toReview = forms
                .findByVinculoSupervisorIdAndStatusOrderByEnviadaEmAsc(supervisor.getId(), StatusFicha.AGUARDANDO_SUPERVISOR)
                .stream()
                .map(form -> {
                    YearMonth reference = YearMonth.from(form.getReferencia());
                    Vinculo link = form.getVinculo();
                    return new ReviewQueueResponse.PendingForm(form.getId(), ReferenceMonth.format(reference),
                            link.getPessoa().getNome(), link.getTipo(), link.getProjeto(), form.getEnviadaEm(),
                            ReferenceMonth.reviewDeadline(reference), sessionCount(form));
                })
                .toList();

        Map<UUID, FichaMensal> currentByLink = forms
                .findByVinculoSupervisorIdAndReferencia(supervisor.getId(), ReferenceMonth.firstDay(current))
                .stream()
                .collect(Collectors.toMap(form -> form.getVinculo().getId(), Function.identity()));

        List<ReviewQueueResponse.NotSubmitted> notSubmitted = links.findBySupervisorIdOrderByPessoaNomeAsc(supervisor.getId())
                .stream()
                .filter(link -> MonthlyFormService.activeIn(link, current))
                .map(link -> {
                    FichaMensal form = currentByLink.get(link.getId());
                    StatusFicha status = form == null ? null : form.getStatus();
                    return new ReviewQueueResponse.NotSubmitted(link.getId(), link.getPessoa().getNome(), link.getTipo(),
                            link.getProjeto(), status, form == null ? 0 : sessionCount(form));
                })
                .filter(item -> item.status() == null || item.status() == StatusFicha.RASCUNHO || item.status() == StatusFicha.DEVOLVIDA)
                .toList();

        return new ReviewQueueResponse(ReferenceMonth.format(current), ReferenceMonth.deadline(current),
                ReferenceMonth.reviewDeadline(current), toReview, notSubmitted);
    }

    @Transactional(readOnly = true)
    public ReviewFormResponse get(Pessoa supervisor, UUID formId) {
        return toResponse(supervisedForm(supervisor, formId));
    }

    @Transactional
    public ReviewFormResponse validate(Pessoa supervisor, UUID formId) {
        FichaMensal form = awaitingReview(supervisor, formId);
        checkSessionRecords(form);
        int validatedRecords = validateAwaitingRecords(form, supervisor);
        form.setStatus(StatusFicha.VALIDADA);
        record(form, supervisor, TipoEventoFicha.VALIDADA, validatedRecords == 0 ? null
                : validatedRecords == 1 ? "1 prontuário validado junto com a ficha."
                : validatedRecords + " prontuários validados junto com a ficha.");
        return toResponse(forms.saveAndFlush(form));
    }

    /** Devolve para correção e, se o supervisor permitir, registra a exceção de salas até a data informada. */
    @Transactional
    public ReviewFormResponse returnForCorrection(Pessoa supervisor, UUID formId, ReturnFormRequest request) {
        FichaMensal form = awaitingReview(supervisor, formId);
        String reason = request.reason().strip();
        LocalDate allowedUntil = request.roomsAllowedUntil();
        if (allowedUntil != null && allowedUntil.isBefore(LocalDate.now(clock))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A data da exceção de salas não pode estar no passado.");
        }

        form.setStatus(StatusFicha.DEVOLVIDA);
        record(form, supervisor, TipoEventoFicha.DEVOLVIDA, reason);

        if (allowedUntil != null) {
            ExcecaoSupervisor exception = new ExcecaoSupervisor();
            exception.setPessoa(form.getVinculo().getPessoa());
            exception.setSupervisor(supervisor);
            exception.setMotivo(reason);
            exception.setValidaAte(allowedUntil);
            exception.setCriadoEm(LocalDateTime.now(clock));
            exceptions.save(exception);
        }
        return toResponse(forms.saveAndFlush(form));
    }

    /** Ficha de vínculo que não é do supervisor responde 404: nem confirma que existe. */
    private FichaMensal supervisedForm(Pessoa supervisor, UUID formId) {
        return forms.findById(formId)
                .filter(form -> form.getVinculo().getSupervisor() != null
                        && form.getVinculo().getSupervisor().getId().equals(supervisor.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ficha não encontrada."));
    }

    private FichaMensal awaitingReview(Pessoa supervisor, UUID formId) {
        FichaMensal form = supervisedForm(supervisor, formId);
        if (form.getStatus() != StatusFicha.AGUARDANDO_SUPERVISOR) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Esta ficha não está aguardando validação.");
        }
        return form;
    }

    /** Validar a ficha valida também os prontuários dela que aguardavam conferência. Devolve quantos foram. */
    private int validateAwaitingRecords(FichaMensal form, Pessoa supervisor) {
        LocalDateTime now = LocalDateTime.now(clock);
        int count = 0;
        for (LinhaFicha row : form.getLinhas()) {
            for (SessaoFicha session : row.getSessoes()) {
                Prontuario record = session.getProntuario();
                if (record == null || record.getStatus() != StatusProntuario.AGUARDANDO_SUPERVISOR) {
                    continue;
                }
                record.setStatus(StatusProntuario.VALIDADO);
                record.setAtualizadoEm(now);
                EventoProntuario event = new EventoProntuario();
                event.setProntuario(record);
                event.setAutor(supervisor);
                event.setAcao(AcaoEventoProntuario.VALIDADO);
                event.setComentario("Validado junto com a ficha do mês.");
                event.setOcorridoEm(now);
                event.setSequencia(record.getEventos().size());
                record.getEventos().add(event);
                count++;
            }
        }
        return count;
    }

    /**
     * Mesma regra do envio: a ficha só é validada com o prontuário de cada sessão enviado ao supervisor.
     * Pega a ficha enviada antes da regra existir; para ela, o caminho é devolver para correção.
     */
    private void checkSessionRecords(FichaMensal form) {
        if (form.getJustificativaSemAtendimento() != null) {
            return;
        }
        // devolvido e ainda não corrigido: validar a ficha aprovaria o que o próprio supervisor pediu para corrigir
        List<String> returned = form.getLinhas().stream()
                .map(row -> sessionsWhere(row, session -> session.getProntuario() != null
                        && session.getProntuario().getStatus() == StatusProntuario.DEVOLVIDO))
                .filter(text -> !text.isEmpty())
                .toList();
        if (!returned.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Prontuários devolvidos e ainda não corrigidos: "
                    + String.join("; ", returned) + ". Espere a correção ou devolva a ficha.");
        }
        if (!requireSessionRecords) {
            return;
        }
        List<String> missing = form.getLinhas().stream()
                .map(ReviewService::sessionsWithoutSentRecord)
                .filter(text -> !text.isEmpty())
                .toList();
        if (!missing.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Sessões sem prontuário enviado: " + String.join("; ", missing)
                    + ". Devolva a ficha para quem atendeu registrar os prontuários.");
        }
    }

    /** "Luana P. Costa (03/11, 10/11)", ou vazio se todas as sessões da linha têm prontuário enviado. */
    private static String sessionsWithoutSentRecord(LinhaFicha row) {
        return sessionsWhere(row, session -> session.getProntuario() == null
                || session.getProntuario().getStatus() == StatusProntuario.RASCUNHO);
    }

    private static String sessionsWhere(LinhaFicha row, Predicate<SessaoFicha> condition) {
        List<String> dates = row.getSessoes().stream()
                .filter(condition)
                .map(session -> session.getData())
                .sorted()
                .map(DAY_MONTH::format)
                .toList();
        return dates.isEmpty() ? "" : row.getUsuario().getPessoa().getNome() + " (" + String.join(", ", dates) + ")";
    }

    private void record(FichaMensal form, Pessoa author, TipoEventoFicha type, String description) {
        EventoFicha event = new EventoFicha();
        event.setFicha(form);
        event.setAutor(author);
        event.setTipo(type);
        event.setDescricao(description);
        event.setOcorridoEm(LocalDateTime.now(clock));
        events.save(event);
    }

    private static int sessionCount(FichaMensal form) {
        return form.getLinhas().stream().mapToInt(row -> row.getSessoes().size()).sum();
    }

    private ReviewFormResponse toResponse(FichaMensal form) {
        Vinculo link = form.getVinculo();
        List<ReviewFormResponse.Event> history = events.findByFichaIdOrderByOcorridoEmAsc(form.getId()).stream()
                .map(event -> new ReviewFormResponse.Event(event.getTipo(), event.getAutor().getNome(), event.getDescricao(),
                        event.getOcorridoEm()))
                .toList();
        ReviewFormResponse.RoomException roomException = exceptions
                .findFirstByPessoaIdAndValidaAteGreaterThanEqualOrderByValidaAteDesc(link.getPessoa().getId(), LocalDate.now(clock))
                .map(exception -> new ReviewFormResponse.RoomException(exception.getValidaAte(), exception.getMotivo(),
                        exception.getSupervisor().getNome()))
                .orElse(null);
        return new ReviewFormResponse(link.getPessoa().getNome(), link.getTipo(), link.getProjeto(),
                ReferenceMonth.reviewDeadline(YearMonth.from(form.getReferencia())), monthlyForms.toSupervisorResponse(form), history,
                roomException);
    }
}
