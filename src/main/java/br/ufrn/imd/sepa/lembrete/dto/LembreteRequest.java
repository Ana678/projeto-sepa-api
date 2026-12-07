package br.ufrn.imd.sepa.lembrete.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import java.util.UUID;

public record LembreteRequest(
        @NotBlank
        @Pattern(regexp = "\\d{4}-(0[1-9]|1[0-2])")
        String referencia,
        List<UUID> vinculoIds
) {
}
