package br.ufrn.imd.sepa.review.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** {@code roomsAllowedUntil} null: o atuante não pode usar as salas enquanto corrige. */
public record ReturnFormRequest(@NotBlank @Size(max = 2000) String reason, LocalDate roomsAllowedUntil) {
}
