package br.ufrn.imd.sepa.nadaconsta.dto;

import jakarta.validation.constraints.NotNull;

/** Marca (ou desmarca) que o ano do discente já foi incluído no SIPAC. */
public record SipacRequest(@NotNull Integer ano, @NotNull Boolean inserido) {
}
