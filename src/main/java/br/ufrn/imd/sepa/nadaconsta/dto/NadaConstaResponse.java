package br.ufrn.imd.sepa.nadaconsta.dto;

import br.ufrn.imd.sepa.enums.OrigemPendencia;
import br.ufrn.imd.sepa.enums.StatusFicha;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Histórico do discente em todos os anos em que atuou no SEPA, com o que ainda impede o Nada Consta. */
public record NadaConstaResponse(
        UUID pessoaId,
        String nome,
        boolean podeEmitir,
        int totalPendencias,
        List<Ano> anos) {

    public record Ano(int ano, boolean inseridoSipac, List<Vinculo> vinculos, List<Pendencia> pendencias) {
    }

    public record Vinculo(UUID vinculoId, TipoVinculo tipo, String projeto, String supervisor, LocalDate dataInicio,
            LocalDate dataFim) {
    }

    /**
     * Ficha do sistema: {@code id} nulo, {@code referencia} e {@code situacaoFicha} preenchidas (nula: não foi enviada).
     * Registrada (planilhas de anos anteriores ou SigSaúde): {@code id} preenchido, pode ser marcada como resolvida.
     */
    public record Pendencia(UUID id, OrigemPendencia origem, String descricao, String referencia, StatusFicha situacaoFicha,
            UUID vinculoId) {
    }
}
