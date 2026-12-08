package br.ufrn.imd.sepa.activity.dto;

import br.ufrn.imd.sepa.entity.Pessoa;
import java.util.UUID;

public record PersonRef(UUID id, String name) {

    public static PersonRef of(Pessoa person) {
        return person == null ? null : new PersonRef(person.getId(), person.getNome());
    }
}
