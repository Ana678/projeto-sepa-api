package br.ufrn.imd.sepa.sessionrecord.dto;

import jakarta.validation.constraints.Size;

public record ValidateSessionRecordRequest(@Size(max = 2000) String comment) {
}
