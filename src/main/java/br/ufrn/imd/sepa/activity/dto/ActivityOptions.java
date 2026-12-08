package br.ufrn.imd.sepa.activity.dto;

import java.util.List;
import java.util.UUID;

/** O que o formulário oferece: projetos e, para as supervisões, cada supervisor com os atuantes que acompanha. */
public record ActivityOptions(List<ProjectRef> projects, List<Supervisor> supervisors) {

    public record Supervisor(UUID id, String name, List<PersonRef> practitioners) {
    }
}
