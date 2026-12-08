package br.ufrn.imd.sepa.serviceuser.dto;

import br.ufrn.imd.sepa.entity.MudancaSituacao;
import br.ufrn.imd.sepa.enums.Desfecho;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record StatusChange(UUID id, Desfecho outcome, Desfecho secondOutcome, LocalDate date, String note,
        String registeredBy, LocalDateTime registeredAt) {

    public static StatusChange of(MudancaSituacao change) {
        return new StatusChange(change.getId(), change.getDesfecho1(), change.getDesfecho2(), change.getData(),
                change.getObservacao(), change.getRegistradaPor().getNome(), change.getRegistradaEm());
    }
}
