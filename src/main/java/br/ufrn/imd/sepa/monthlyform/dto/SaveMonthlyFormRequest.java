package br.ufrn.imd.sepa.monthlyform.dto;

import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import br.ufrn.imd.sepa.enums.SituacaoMes;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Um {@code id} de linha que não é de linha salva (ex.: id temporário do navegador) cria uma linha nova. */
public record SaveMonthlyFormRequest(
        boolean noSessions,
        @Size(max = 1000) String noSessionsReason,
        @NotNull @Valid List<Row> rows) {

    public record Row(
            String id,
            @NotNull UUID serviceUserId,
            @NotNull ModalidadeTipo modality,
            SituacaoMes status,
            @Size(max = 2000) String note,
            List<LocalDate> dates) {
    }
}
