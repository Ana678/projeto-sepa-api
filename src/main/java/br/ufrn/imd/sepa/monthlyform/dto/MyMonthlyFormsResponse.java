package br.ufrn.imd.sepa.monthlyform.dto;

import br.ufrn.imd.sepa.enums.StatusFicha;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record MyMonthlyFormsResponse(String currentReference, LocalDate currentDeadline, List<Link> links, List<FormSummary> history) {

    public record Link(UUID id, TipoVinculo type, String project, String supervisorName, FormSummary currentForm) {
    }

    public record FormSummary(UUID id, UUID linkId, String reference, StatusFicha status, LocalDateTime submittedAt, int sessionCount,
            String returnReason) {
    }
}
