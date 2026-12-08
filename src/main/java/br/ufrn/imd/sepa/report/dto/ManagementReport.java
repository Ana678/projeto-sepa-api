package br.ufrn.imd.sepa.report.dto;

import java.util.List;

/** Relatório de Gestão: atendimentos e atividades coletivas no espaço do SEPA. */
public record ManagementReport(Coverage coverage, Attendance attendance, List<ActivitySummary> activities) {
}
