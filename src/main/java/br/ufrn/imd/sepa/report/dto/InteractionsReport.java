package br.ufrn.imd.sepa.report.dto;

import java.util.List;

/** Relatório do Interações (SIGAA): atendimentos e as ações coletivas fora do espaço do SEPA. */
public record InteractionsReport(Coverage coverage, Attendance attendance, List<ActivitySummary> actionsOutsideSepa) {
}
