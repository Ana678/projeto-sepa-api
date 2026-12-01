package br.ufrn.imd.sepa.monthlyform;

import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import br.ufrn.imd.sepa.enums.SituacaoMes;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

public record MonthlyFormDraft(YearMonth reference, boolean noSessions, String noSessionsReason, List<Row> rows) {

    public record Row(String id, UUID serviceUserId, ModalidadeTipo modality, SituacaoMes status, String note, List<LocalDate> dates) {
    }
}
