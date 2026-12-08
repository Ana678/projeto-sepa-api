package br.ufrn.imd.sepa.activity.dto;

import br.ufrn.imd.sepa.entity.Projeto;
import java.util.UUID;

/** {@code own}: projeto próprio do SEPA, fora do relatório do Interações. */
public record ProjectRef(UUID id, String name, boolean own) {

    public static ProjectRef of(Projeto project) {
        return project == null ? null : new ProjectRef(project.getId(), project.getNome(), project.getProprio());
    }
}
