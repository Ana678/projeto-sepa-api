package br.ufrn.imd.sepa.notificacao.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record NotificacaoResponse(
        UUID id,
        String titulo,
        String mensagem,
        String referencia,
        LocalDateTime criadaEm,
        LocalDateTime lidaEm
) {
}
