package br.ufrn.imd.sepa.liberacao.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record RetiradaChaveResponse(
        UUID retiradaId,
        UUID pessoaId,
        String nome,
        LocalDateTime retiradaEm,
        LocalDateTime prazoRegularizacao,
        boolean bloqueada
) {
}
