package br.ufrn.imd.sepa.report;

import br.ufrn.imd.sepa.enums.CategoriaAtividade;
import java.time.LocalDate;

/** Uma atividade coletiva. {@code ownProject}: de projeto próprio do SEPA, fora do relatório do Interações. */
public record ActivityRow(LocalDate date, CategoriaAtividade category, int participations, boolean atSepa,
        boolean ownProject, String supervisorName) {

    public boolean isSupervision() {
        return category == CategoriaAtividade.SUPERVISAO;
    }
}
