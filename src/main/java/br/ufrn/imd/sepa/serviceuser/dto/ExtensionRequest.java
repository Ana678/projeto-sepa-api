package br.ufrn.imd.sepa.serviceuser.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record ExtensionRequest(@NotBlank @Size(max = 150) String authorizedBy, @NotNull LocalDate authorizedOn,
        @NotBlank @Size(max = 1000) String reason) {
}
