package br.ufrn.imd.sepa.sessionrecord.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Na devolução o comentário é obrigatório: diz o que precisa ser corrigido. */
public record ReturnSessionRecordRequest(@NotBlank @Size(max = 2000) String comment) {
}
