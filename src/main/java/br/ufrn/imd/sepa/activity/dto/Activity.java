package br.ufrn.imd.sepa.activity.dto;

import br.ufrn.imd.sepa.entity.AtividadeColetiva;
import br.ufrn.imd.sepa.enums.CategoriaAtividade;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public record Activity(UUID id, LocalDate date, String title, CategoriaAtividade category, ProjectRef project,
        boolean atSepa, String location, int participations, PersonRef supervisor, List<PersonRef> attendees) {

    public static Activity of(AtividadeColetiva activity) {
        return new Activity(activity.getId(), activity.getData(), activity.getTitulo(), activity.getCategoria(),
                ProjectRef.of(activity.getProjeto()), activity.getNoEspacoSEPA(), activity.getLocal(),
                activity.getParticipacoes(), PersonRef.of(activity.getSupervisor()),
                activity.getPresentes().stream().map(PersonRef::of).sorted(Comparator.comparing(PersonRef::name)).toList());
    }
}
