package br.ufrn.imd.sepa.monthlyform.dto;

import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import br.ufrn.imd.sepa.enums.SituacaoMes;
import br.ufrn.imd.sepa.enums.StatusFicha;
import br.ufrn.imd.sepa.enums.StatusProntuario;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** {@code id} é null enquanto a ficha nunca foi salva; {@code reference} é "yyyy-MM". */
public record MonthlyFormResponse(
        UUID id,
        UUID linkId,
        String reference,
        StatusFicha status,
        LocalDateTime submittedAt,
        LocalDate deadline,
        boolean editable,
        boolean noSessions,
        String noSessionsReason,
        String returnReason,
        List<Row> rows) {

    /** {@code sessions} traz as datas já salvas com o prontuário de cada uma (só a situação, nunca o texto). */
    public record Row(UUID id, UUID serviceUserId, String serviceUserName, ModalidadeTipo modality, SituacaoMes status, String note,
            List<LocalDate> dates, List<Session> sessions) {
    }

    /** {@code recordId} e {@code recordStatus} são null quando a sessão ainda não tem prontuário. */
    public record Session(UUID id, LocalDate date, UUID recordId, StatusProntuario recordStatus) {
    }
}
