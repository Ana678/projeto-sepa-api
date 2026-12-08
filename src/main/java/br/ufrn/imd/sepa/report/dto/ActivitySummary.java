package br.ufrn.imd.sepa.report.dto;

import br.ufrn.imd.sepa.enums.CategoriaAtividade;

public record ActivitySummary(CategoriaAtividade category, long activities, long participations) {
}
