package br.ufrn.imd.sepa.sessionrecord.dto;

import jakarta.validation.constraints.Size;

/** {@code reply}: resposta opcional ao supervisor, guardada no reenvio de um prontuário devolvido. */
public record UpdateSessionRecordRequest(String text, boolean submit, @Size(max = 2000) String reply) {
}
