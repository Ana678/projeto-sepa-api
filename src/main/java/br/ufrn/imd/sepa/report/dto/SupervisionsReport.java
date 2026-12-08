package br.ufrn.imd.sepa.report.dto;

import java.util.List;

/** Relatório de Supervisões: encontros e participações por supervisor e mês. */
public record SupervisionsReport(Coverage coverage, List<Row> rows) {

    public record Row(String supervisorName, String reference, long meetings, long participations) {
    }
}
