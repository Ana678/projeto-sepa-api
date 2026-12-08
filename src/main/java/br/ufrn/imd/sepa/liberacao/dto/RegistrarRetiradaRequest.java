package br.ufrn.imd.sepa.liberacao.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record RegistrarRetiradaRequest(
        @NotNull UUID pessoaId
) {
}
