package br.ufrn.imd.sepa.serviceuser;

import static org.assertj.core.api.Assertions.assertThat;

import br.ufrn.imd.sepa.enums.AlertaLimite;
import br.ufrn.imd.sepa.enums.Desfecho;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ServiceLimitTest {

    static final LocalDate FIRST = LocalDate.of(2025, 3, 10);

    @Test
    void alertsFollowTheOneYearLimit() {
        assertThat(ServiceLimit.status(FIRST, false, LocalDate.of(2026, 1, 9))).isEqualTo(AlertaLimite.NO_PRAZO);
        assertThat(ServiceLimit.status(FIRST, false, LocalDate.of(2026, 1, 10))).isEqualTo(AlertaLimite.PERTO_DE_1_ANO);
        assertThat(ServiceLimit.status(FIRST, false, LocalDate.of(2026, 3, 10))).isEqualTo(AlertaLimite.PASSOU_DE_1_ANO);
        assertThat(ServiceLimit.status(FIRST, false, LocalDate.of(2027, 3, 10))).isEqualTo(AlertaLimite.PASSOU_DE_2_ANOS);
    }

    @Test
    void closedCasesAndCasesWithoutSessionsHaveNoDeadline() {
        assertThat(ServiceLimit.status(null, false, LocalDate.of(2026, 3, 10))).isEqualTo(AlertaLimite.SEM_ATENDIMENTO);
        assertThat(ServiceLimit.status(FIRST, true, LocalDate.of(2027, 3, 10))).isEqualTo(AlertaLimite.ENCERRADO);
        assertThat(ServiceLimit.limitDate(null)).isNull();
        assertThat(ServiceLimit.limitDate(FIRST)).isEqualTo(LocalDate.of(2026, 3, 10));
    }

    @Test
    void referralDoesNotCloseTheCase() {
        assertThat(ServiceLimit.closed(Desfecho.EM_ATENDIMENTO, Desfecho.ENCAMINHADO_EXTERNO)).isFalse();
        assertThat(ServiceLimit.closed(Desfecho.ENCAMINHADO_EXTERNO, Desfecho.ENCERRADO_ALTA)).isTrue();
    }
}
