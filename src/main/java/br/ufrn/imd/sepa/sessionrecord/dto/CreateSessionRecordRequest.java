package br.ufrn.imd.sepa.sessionrecord.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** {@code submit} true: já envia ao supervisor; false: fica como rascunho. */
public record CreateSessionRecordRequest(@NotNull UUID sessionId, String text, boolean submit) {
}
