package br.ufrn.imd.sepa.sessionrecord.dto;

import br.ufrn.imd.sepa.enums.AcaoEventoProntuario;
import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import br.ufrn.imd.sepa.enums.StatusProntuario;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Prontuário de uma sessão. Só vai para quem atendeu e para o supervisor do vínculo (rascunho, só para quem atendeu). */
public record SessionRecordResponse(
        UUID id,
        UUID sessionId,
        LocalDate date,
        UUID serviceUserId,
        String serviceUserName,
        ModalidadeTipo modality,
        String practitionerName,
        String supervisorName,
        StatusProntuario status,
        String text,
        List<Event> events) {

    public record Event(AcaoEventoProntuario action, String authorName, String comment, LocalDateTime occurredAt) {
    }
}
