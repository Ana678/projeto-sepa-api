package br.ufrn.imd.sepa.report.dto;

import java.time.LocalDate;

/**
 * Até onde os dados chegam: o último mês com ficha validada e quantas fichas do período ainda não foram validadas.
 */
public record Coverage(LocalDate start, LocalDate end, String lastValidatedReference, long pendingForms) {
}
