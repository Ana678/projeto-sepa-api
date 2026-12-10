package br.ufrn.imd.sepa.sessionrecord.dto;

import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Prontuários de quem atendeu e as sessões das fichas dele, até hoje, que ainda estão sem prontuário (é delas que sai
 * um prontuário novo: a sessão nasce na ficha do mês).
 */
public record MySessionRecordsResponse(List<SessionRecordResponse> records, List<SessionWithoutRecord> sessionsWithoutRecord) {

    public record SessionWithoutRecord(UUID sessionId, LocalDate date, UUID serviceUserId, String serviceUserName,
            ModalidadeTipo modality, String supervisorName) {
    }
}
