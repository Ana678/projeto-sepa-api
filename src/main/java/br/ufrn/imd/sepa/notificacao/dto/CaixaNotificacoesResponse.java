package br.ufrn.imd.sepa.notificacao.dto;

import java.util.List;

public record CaixaNotificacoesResponse(
        List<NotificacaoResponse> notificacoes,
        long naoLidas
) {
}
