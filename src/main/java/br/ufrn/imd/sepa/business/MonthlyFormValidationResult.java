package br.ufrn.imd.sepa.business;

import java.util.List;

public record MonthlyFormValidationResult(List<String> errors) {

    public MonthlyFormValidationResult {
        errors = List.copyOf(errors);
    }

    public boolean isValid() {
        return errors.isEmpty();
    }
}
