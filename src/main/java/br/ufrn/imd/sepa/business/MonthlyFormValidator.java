package br.ufrn.imd.sepa.business;

import br.ufrn.imd.sepa.entity.FichaMensal;
import br.ufrn.imd.sepa.entity.LinhaFicha;
import br.ufrn.imd.sepa.entity.SessaoFicha;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class MonthlyFormValidator {

    public static final int SUBMISSION_DEADLINE_DAY = 5;

    public MonthlyFormValidationResult validate(FichaMensal form, LocalDate submissionDate) {
        List<String> errors = new ArrayList<>();

        if (form == null) {
            return new MonthlyFormValidationResult(List.of("form.required"));
        }
        if (form.getReferencia() == null) {
            errors.add("form.reference.required");
        }
        if (form.getVinculo() == null) {
            errors.add("form.link.required");
        }
        if (submissionDate == null) {
            errors.add("form.submissionDate.required");
        } else if (form.getReferencia() != null
                && submissionDate.isAfter(submissionDeadline(form.getReferencia()))) {
            errors.add("form.submissionDeadline.exceeded");
        }

        List<LinhaFicha> lines = form.getLinhas();
        if ((lines == null || lines.isEmpty())
                && isBlank(form.getJustificativaSemAtendimento())) {
            errors.add("form.noAttendanceJustification.required");
        }

        if (lines != null) {
            for (int lineIndex = 0; lineIndex < lines.size(); lineIndex++) {
                validateLine(lines.get(lineIndex), lineIndex, form.getReferencia(), submissionDate, errors);
            }
        }

        return new MonthlyFormValidationResult(errors);
    }

    public LocalDate submissionDeadline(LocalDate referenceDate) {
        return YearMonth.from(referenceDate).plusMonths(1).atDay(SUBMISSION_DEADLINE_DAY);
    }

    private void validateLine(
            LinhaFicha line,
            int lineIndex,
            LocalDate referenceDate,
            LocalDate submissionDate,
            List<String> errors) {
        String errorPrefix = "lines[" + lineIndex + "]";
        if (line == null) {
            errors.add(errorPrefix + ".required");
            return;
        }
        if (line.getUsuario() == null) {
            errors.add(errorPrefix + ".user.required");
        }
        if (line.getModalidade() == null) {
            errors.add(errorPrefix + ".modality.required");
        }
        if (line.getSituacao() == null) {
            errors.add(errorPrefix + ".monthlyStatus.required");
        }

        Set<LocalDate> sessionDates = new HashSet<>();
        if (line.getSessoes() == null) {
            return;
        }
        for (SessaoFicha session : line.getSessoes()) {
            if (session == null || session.getData() == null) {
                errors.add(errorPrefix + ".sessions.date.required");
                continue;
            }
            if (!sessionDates.add(session.getData())) {
                errors.add(errorPrefix + ".sessions.date.duplicated");
            }
            if (referenceDate != null
                    && !YearMonth.from(session.getData()).equals(YearMonth.from(referenceDate))) {
                errors.add(errorPrefix + ".sessions.date.outsideReference");
            }
            if (submissionDate != null && session.getData().isAfter(submissionDate)) {
                errors.add(errorPrefix + ".sessions.date.inFuture");
            }
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
