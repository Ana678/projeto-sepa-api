package br.ufrn.imd.sepa.report;

import br.ufrn.imd.sepa.enums.CategoriaAtividade;
import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import br.ufrn.imd.sepa.enums.VinculoUFRN;
import br.ufrn.imd.sepa.monthlyform.ReferenceMonth;
import br.ufrn.imd.sepa.report.dto.ActivitySummary;
import br.ufrn.imd.sepa.report.dto.Attendance;
import br.ufrn.imd.sepa.report.dto.Coverage;
import br.ufrn.imd.sepa.report.dto.InteractionsReport;
import br.ufrn.imd.sepa.report.dto.ManagementReport;
import br.ufrn.imd.sepa.report.dto.SupervisionsReport;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Relatórios de Gestão, do Interações e de Supervisões (UC10). Todos contam só fichas validadas e dizem até onde os
 * dados chegam. Sem período, vale o ano corrente até hoje.
 */
@Service
@Transactional(readOnly = true)
public class ReportService {

    /** A partir de quantas modalidades o usuário cai na última faixa ("3 ou mais"). */
    static final int MAX_MODALITY_BUCKET = 3;

    private final ReportQueries queries;
    private final Clock clock;

    public ReportService(ReportQueries queries, Clock clock) {
        this.queries = queries;
        this.clock = clock;
    }

    public ManagementReport management(LocalDate start, LocalDate end, ModalidadeTipo modality) {
        Period period = period(start, end);
        return new ManagementReport(coverage(period), attendance(period, modality),
                activities(period, activity -> activity.atSepa()));
    }

    public InteractionsReport interactions(LocalDate start, LocalDate end, ModalidadeTipo modality) {
        Period period = period(start, end);
        return new InteractionsReport(coverage(period), attendance(period, modality),
                activities(period, activity -> !activity.atSepa() && !activity.ownProject()));
    }

    public SupervisionsReport supervisions(LocalDate start, LocalDate end) {
        Period period = period(start, end);
        List<SupervisionsReport.Row> rows = queries.activities(period.start(), period.end()).stream()
                .filter(ActivityRow::isSupervision)
                .collect(Collectors.groupingBy(
                        activity -> Map.entry(activity.supervisorName(), YearMonth.from(activity.date()))))
                .entrySet().stream()
                .map(group -> new SupervisionsReport.Row(group.getKey().getKey(), ReferenceMonth.format(group.getKey().getValue()),
                        group.getValue().size(), group.getValue().stream().mapToLong(ActivityRow::participations).sum()))
                .sorted(Comparator.comparing(SupervisionsReport.Row::supervisorName).thenComparing(SupervisionsReport.Row::reference))
                .toList();
        return new SupervisionsReport(coverage(period), rows);
    }

    private record Period(LocalDate start, LocalDate end) {
    }

    private Period period(LocalDate start, LocalDate end) {
        LocalDate today = LocalDate.now(clock);
        Period period = new Period(start != null ? start : today.withDayOfYear(1), end != null ? end : today);
        if (period.start().isAfter(period.end())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O início do período precisa ser antes do fim.");
        }
        return period;
    }

    private Coverage coverage(Period period) {
        LocalDate last = queries.lastValidatedReference(period.end());
        return new Coverage(period.start(), period.end(), last == null ? null : ReferenceMonth.format(YearMonth.from(last)),
                queries.pendingForms(period.start().withDayOfMonth(1), period.end()));
    }

    private Attendance attendance(Period period, ModalidadeTipo modality) {
        List<SessionRow> all = queries.validatedSessions(period.start(), period.end());
        List<SessionRow> sessions = modality == null ? all : all.stream().filter(row -> row.modality() == modality).toList();

        // usuário -> todas as modalidades do período, mesmo com filtro: "em quantas modalidades" é sobre o usuário
        Map<String, Set<ModalidadeTipo>> modalitiesByUser = all.stream()
                .collect(Collectors.groupingBy(SessionRow::uniqueKey,
                        Collectors.mapping(SessionRow::modality, Collectors.toSet())));
        Map<String, SessionRow> users = distinctUsers(sessions);

        List<Attendance.ModalitySpread> spread = IntStream.rangeClosed(1, MAX_MODALITY_BUCKET)
                .mapToObj(count -> new Attendance.ModalitySpread(count, users.keySet().stream()
                        .filter(user -> Math.min(modalitiesByUser.get(user).size(), MAX_MODALITY_BUCKET) == count)
                        .count()))
                .toList();

        List<Attendance.ModalityRow> byModality = sessions.stream()
                .collect(Collectors.groupingBy(SessionRow::modality, () -> new EnumMap<>(ModalidadeTipo.class),
                        Collectors.toList()))
                .entrySet().stream()
                .map(group -> {
                    Map<String, SessionRow> modalityUsers = distinctUsers(group.getValue());
                    return new Attendance.ModalityRow(group.getKey(), modalityUsers.size(), group.getValue().size(),
                            countByUfrnLink(modalityUsers.values()));
                })
                .toList();

        List<Attendance.CourseRow> studentsByCourse = users.values().stream()
                .filter(user -> user.ufrnLink() == VinculoUFRN.ALUNO)
                .collect(Collectors.groupingBy(user -> user.course() == null || user.course().isBlank() ? "Não informado" : user.course(),
                        Collectors.counting()))
                .entrySet().stream()
                .map(entry -> new Attendance.CourseRow(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparingLong(Attendance.CourseRow::users).reversed().thenComparing(Attendance.CourseRow::course))
                .toList();

        Map<TipoVinculo, Long> sessionsByPractitionerLink = sessions.stream()
                .collect(Collectors.groupingBy(SessionRow::practitionerLink, () -> new EnumMap<>(TipoVinculo.class),
                        Collectors.counting()));

        return new Attendance(users.size(), sessions.size(), spread, byModality, countByUfrnLink(users.values()),
                studentsByCourse, sessionsByPractitionerLink);
    }

    private List<ActivitySummary> activities(Period period, Predicate<ActivityRow> where) {
        return queries.activities(period.start(), period.end()).stream()
                .filter(activity -> !activity.isSupervision() && where.test(activity))
                .collect(Collectors.groupingBy(ActivityRow::category, () -> new EnumMap<>(CategoriaAtividade.class),
                        Collectors.toList()))
                .entrySet().stream()
                .map(group -> new ActivitySummary(group.getKey(), group.getValue().size(),
                        group.getValue().stream().mapToLong(ActivityRow::participations).sum()))
                .toList();
    }

    private static Map<String, SessionRow> distinctUsers(List<SessionRow> rows) {
        return rows.stream().collect(Collectors.toMap(SessionRow::uniqueKey, row -> row, (first, other) -> first));
    }

    private static Map<VinculoUFRN, Long> countByUfrnLink(Collection<SessionRow> users) {
        return users.stream()
                .collect(Collectors.groupingBy(SessionRow::ufrnLink, () -> new EnumMap<>(VinculoUFRN.class), Collectors.counting()));
    }
}
