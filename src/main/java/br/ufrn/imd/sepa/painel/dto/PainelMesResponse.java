package br.ufrn.imd.sepa.painel.dto;

import br.ufrn.imd.sepa.enums.TipoVinculo;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record PainelMesResponse(
        String mes,
        Resumo resumo,
        List<Item> fichas
) {
    public enum Situacao {
        NAO_INICIADA,
        RASCUNHO,
        ENVIADA,
        VALIDADA
    }

    public record Resumo(
            long total,
            long naoIniciadas,
            long rascunhos,
            long enviadas,
            long validadas
    ) {
    }

    public record Item(
            UUID vinculoId,
            UUID atuanteId,
            String atuanteNome,
            TipoVinculo vinculo,
            String projeto,
            String supervisorNome,
            Situacao situacao,
            LocalDateTime enviadaEm,
            int sessoes
    ) {
    }
}
