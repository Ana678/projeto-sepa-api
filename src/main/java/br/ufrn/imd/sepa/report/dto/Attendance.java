package br.ufrn.imd.sepa.report.dto;

import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import br.ufrn.imd.sepa.enums.VinculoUFRN;
import java.util.List;
import java.util.Map;

/** Usuários sem duplicidade e atendimentos do período, a partir das fichas validadas. */
public record Attendance(long uniqueUsers, long sessions, List<ModalitySpread> usersByModalityCount,
        List<ModalityRow> byModality, Map<VinculoUFRN, Long> usersByUfrnLink, List<CourseRow> studentsByCourse,
        Map<TipoVinculo, Long> sessionsByPractitionerLink) {

    /** Quantos usuários foram atendidos em 1, 2 ou 3 ou mais modalidades. */
    public record ModalitySpread(int modalities, long users) {
    }

    public record ModalityRow(ModalidadeTipo modality, long users, long sessions, Map<VinculoUFRN, Long> usersByUfrnLink) {
    }

    public record CourseRow(String course, long users) {
    }
}
