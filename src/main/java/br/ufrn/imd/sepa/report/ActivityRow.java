package br.ufrn.imd.sepa.report;

import br.ufrn.imd.sepa.enums.CategoriaAtividade;
import java.time.LocalDate;

/** Uma atividade coletiva; com supervisor, é um encontro de supervisão. */
public record ActivityRow(LocalDate date, CategoriaAtividade category, int participations, boolean atSepa,
        String supervisorName) {

    public boolean isSupervision() {
        return supervisorName != null;
    }
}
