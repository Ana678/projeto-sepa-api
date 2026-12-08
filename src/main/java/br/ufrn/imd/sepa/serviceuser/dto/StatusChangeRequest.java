package br.ufrn.imd.sepa.serviceuser.dto;

import br.ufrn.imd.sepa.enums.Desfecho;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** {@code secondOutcome} é opcional: um encaminhamento, por exemplo, não encerra o atendimento no SEPA. */
public record StatusChangeRequest(@NotNull Desfecho outcome, Desfecho secondOutcome, @NotNull LocalDate date,
        @NotBlank @Size(max = 1000) String note) {
}
