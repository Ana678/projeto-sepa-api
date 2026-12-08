package br.ufrn.imd.sepa.activity.dto;

import br.ufrn.imd.sepa.enums.CategoriaAtividade;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Fora do SEPA, o local é obrigatório. Supervisão pede o supervisor e os atuantes presentes, que viram as
 * participações; nas demais categorias, as participações são informadas.
 */
public record ActivityRequest(
        @NotNull LocalDate date,
        @NotBlank @Size(max = 180) String title,
        @NotNull CategoriaAtividade category,
        UUID projectId,
        @NotNull Boolean atSepa,
        @Size(max = 150) String location,
        @Positive Integer participations,
        UUID supervisorId,
        List<UUID> attendeeIds) {
}
