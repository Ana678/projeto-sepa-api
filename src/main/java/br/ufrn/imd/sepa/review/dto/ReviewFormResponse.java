package br.ufrn.imd.sepa.review.dto;

import br.ufrn.imd.sepa.enums.TipoEventoFicha;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import br.ufrn.imd.sepa.monthlyform.dto.MonthlyFormResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** {@code roomException} é a exceção de salas ainda em vigor para o atuante, se houver. */
public record ReviewFormResponse(
        String practitionerName,
        TipoVinculo linkType,
        String project,
        LocalDate reviewDeadline,
        MonthlyFormResponse form,
        List<Event> history,
        RoomException roomException) {

    public record Event(TipoEventoFicha type, String authorName, String description, LocalDateTime occurredAt) {
    }

    public record RoomException(LocalDate validUntil, String reason, String supervisorName) {
    }
}
