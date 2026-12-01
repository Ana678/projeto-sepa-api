package br.ufrn.imd.sepa.business;

import br.ufrn.imd.sepa.entity.ExcecaoSupervisor;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.Vinculo;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Collection;

@Service
public class PermissionRule {

    public static final int REGULARIZATION_PERIOD_DAYS = 15;

    /**
     * The decision is made per person: a pending issue on any link blocks all
     * links unless a valid supervisor exception applies.
     */
    public PermissionResult evaluate(
            Pessoa person,
            Collection<Vinculo> links,
            boolean hasPendingIssue,
            LocalDate keyWithdrawalDate,
            LocalDate regularizationDate,
            Collection<ExcecaoSupervisor> exceptions,
            LocalDate evaluationDate) {
        if (person == null) {
            return PermissionResult.denied("permission.person.required");
        }
        if (evaluationDate == null) {
            return PermissionResult.denied("permission.date.required");
        }
        if (hasValidException(person, exceptions, evaluationDate)) {
            return PermissionResult.approved();
        }
        if (links == null || links.stream().noneMatch(link ->
                link != null && person.equals(link.getPessoa()))) {
            return PermissionResult.denied("permission.link.missing");
        }
        if (keyWithdrawalDate != null && regularizationDate == null
                && evaluationDate.isAfter(keyWithdrawalDate.plusDays(REGULARIZATION_PERIOD_DAYS))) {
            return PermissionResult.denied("permission.regularization.deadlineExceeded");
        }
        if (hasPendingIssue) {
            return PermissionResult.denied("permission.pendingIssue");
        }
        return PermissionResult.approved();
    }

    private boolean hasValidException(
            Pessoa person,
            Collection<ExcecaoSupervisor> exceptions,
            LocalDate evaluationDate) {
        if (exceptions == null) {
            return false;
        }
        return exceptions.stream().anyMatch(exception ->
                exception != null
                        && person.equals(exception.getPessoa())
                        && exception.getValidaAte() != null
                        && !exception.getValidaAte().isBefore(evaluationDate));
    }
}
