package br.ufrn.imd.sepa.sessionrecord.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import java.util.UUID;

public record SubmitDraftsRequest(@NotEmpty List<UUID> ids) {
}
