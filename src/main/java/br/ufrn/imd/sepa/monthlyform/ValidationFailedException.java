package br.ufrn.imd.sepa.monthlyform;

import java.util.List;

public class ValidationFailedException extends RuntimeException {

    private final transient List<ValidationError> errors;

    public ValidationFailedException(List<ValidationError> errors) {
        super("A ficha tem itens para corrigir.");
        this.errors = List.copyOf(errors);
    }

    public List<ValidationError> getErrors() {
        return errors;
    }
}
