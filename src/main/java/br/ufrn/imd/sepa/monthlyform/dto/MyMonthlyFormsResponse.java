package br.ufrn.imd.sepa.monthlyform.dto;

import br.ufrn.imd.sepa.enums.StatusFicha;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record MyMonthlyFormsResponse(String currentReference, LocalDate currentDeadline, List<Link> links, List<FormSummary> history,
        List<MissingForm> missing) {

    /**
     * Todos os vínculos da pessoa, os ativos no mês corrente primeiro. Quem tem duplo vínculo (ex.: estágio e extensão) tem
     * uma ficha por vínculo. {@code active} false é vínculo encerrado ou ainda não iniciado: só serve para dar nome às fichas
     * do histórico, e {@code currentForm} vem null.
     */
    public record Link(UUID id, TipoVinculo type, String project, String supervisorName, boolean active, FormSummary currentForm) {
    }

    public record FormSummary(UUID id, UUID linkId, String reference, StatusFicha status, LocalDateTime submittedAt, int sessionCount,
            String returnReason) {
    }

    /** Mês passado de um vínculo que ainda não tem ficha: dá para preencher atrasado (o prazo já venceu). */
    public record MissingForm(UUID linkId, String reference, LocalDate deadline) {
    }
}
