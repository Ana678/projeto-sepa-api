package br.ufrn.imd.sepa.nadaconsta.dto;

import java.util.List;
import java.util.UUID;

/** Linha da busca de discentes: quem atuou no SEPA, em que anos e quantas pendências tem. */
public record DiscenteResumo(UUID pessoaId, String nome, List<Integer> anos, int totalPendencias) {
}
