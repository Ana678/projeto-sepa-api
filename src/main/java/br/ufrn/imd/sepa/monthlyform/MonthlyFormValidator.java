package br.ufrn.imd.sepa.monthlyform;

import br.ufrn.imd.sepa.enums.SituacaoMes;
import br.ufrn.imd.sepa.enums.StatusProntuario;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public final class MonthlyFormValidator {

    @FunctionalInterface
    public interface SessionRecordLookup {
        Optional<StatusProntuario> find(UUID serviceUserId, LocalDate date);

        SessionRecordLookup DISABLED = (serviceUserId, date) -> Optional.empty();
    }

    private static final DateTimeFormatter DAY_MONTH = DateTimeFormatter.ofPattern("dd/MM");

    private MonthlyFormValidator() {
    }

    public static List<ValidationError> validate(MonthlyFormDraft form) {
        return validate(form, false, SessionRecordLookup.DISABLED);
    }

    public static List<ValidationError> validate(MonthlyFormDraft form, boolean requireSessionRecords, SessionRecordLookup sessionRecords) {
        List<ValidationError> errors = new ArrayList<>();

        if (form.noSessions()) {
            if (isBlank(form.noSessionsReason())) {
                errors.add(general("NO_SESSIONS_REASON_REQUIRED", "Explique por que não houve atendimentos no mês."));
            }
            return errors;
        }

        if (form.rows().isEmpty()) {
            errors.add(general("NO_ROWS", "Adicione ao menos um usuário atendido ou marque que não houve atendimentos."));
        }

        YearMonth month = form.reference();
        Set<String> seenUserModality = new HashSet<>();

        for (MonthlyFormDraft.Row row : form.rows()) {
            List<LocalDate> dates = row.dates() == null ? List.of() : row.dates();

            if (row.serviceUserId() == null) {
                errors.add(rowError(row, "SERVICE_USER_REQUIRED", "Selecione o usuário."));
            }
            if (dates.isEmpty()) {
                errors.add(rowError(row, "DATES_REQUIRED", "Adicione as datas das sessões."));
            }

            List<LocalDate> outside = dates.stream().filter(d -> !ReferenceMonth.contains(month, d)).toList();
            if (!outside.isEmpty()) {
                errors.add(rowError(row, "DATE_OUTSIDE_MONTH", join(outside) + " não é deste mês."));
            }

            Set<LocalDate> seen = new HashSet<>();
            Set<LocalDate> repeated = new LinkedHashSet<>();
            for (LocalDate date : dates) {
                if (!seen.add(date)) {
                    repeated.add(date);
                }
            }
            if (!repeated.isEmpty()) {
                errors.add(rowError(row, "DUPLICATE_DATE", "Data repetida: " + join(repeated) + "."));
            }

            if (requireSessionRecords && row.serviceUserId() != null) {
                List<LocalDate> inMonth = dates.stream().filter(d -> ReferenceMonth.contains(month, d)).distinct().toList();
                List<LocalDate> missing = inMonth.stream().filter(d -> sessionRecords.find(row.serviceUserId(), d).isEmpty()).toList();
                List<LocalDate> drafts = inMonth.stream()
                        .filter(d -> sessionRecords.find(row.serviceUserId(), d).filter(s -> s == StatusProntuario.RASCUNHO).isPresent())
                        .toList();
                if (!missing.isEmpty()) {
                    errors.add(rowError(row, "SESSION_RECORD_MISSING",
                            "Sem prontuário: " + join(missing) + ". Clique na data para registrar."));
                }
                if (!drafts.isEmpty()) {
                    errors.add(rowError(row, "SESSION_RECORD_DRAFT",
                            "Prontuário em rascunho: " + join(drafts) + ". Clique na data e envie o prontuário."));
                }
            }

            if (row.status() == SituacaoMes.ENCAMINHADO && isBlank(row.note())) {
                errors.add(rowError(row, "REFERRAL_NOTE_REQUIRED", "Informe para onde foi o encaminhamento."));
            }

            if (row.serviceUserId() != null && !seenUserModality.add(row.modality() + "|" + row.serviceUserId())) {
                errors.add(rowError(row, "DUPLICATE_SERVICE_USER", "Usuário repetido nesta modalidade."));
            }
        }

        return errors;
    }

    private static ValidationError general(String code, String message) {
        return new ValidationError(ValidationError.GENERAL, code, message);
    }

    private static ValidationError rowError(MonthlyFormDraft.Row row, String code, String message) {
        return new ValidationError(row.id(), code, message);
    }

    private static String join(java.util.Collection<LocalDate> dates) {
        return dates.stream().map(DAY_MONTH::format).collect(Collectors.joining(", "));
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
