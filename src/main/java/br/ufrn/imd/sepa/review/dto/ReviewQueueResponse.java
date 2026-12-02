package br.ufrn.imd.sepa.review.dto;

import br.ufrn.imd.sepa.enums.StatusFicha;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Fila do supervisor: fichas enviadas esperando validação (de qualquer mês) e, para o mês corrente, os vínculos
 * dele cuja ficha ainda não foi enviada.
 */
public record ReviewQueueResponse(
        String currentReference,
        LocalDate currentDeadline,
        LocalDate currentReviewDeadline,
        List<PendingForm> toReview,
        List<NotSubmitted> notSubmitted) {

    public record PendingForm(UUID id, String reference, String practitionerName, TipoVinculo linkType, String project,
            LocalDateTime submittedAt, LocalDate reviewDeadline, int sessionCount) {
    }

    /** {@code status} é null quando a ficha nem foi iniciada; senão, RASCUNHO ou DEVOLVIDA. */
    public record NotSubmitted(UUID linkId, String practitionerName, TipoVinculo linkType, String project, StatusFicha status,
            int sessionCount) {
    }
}
