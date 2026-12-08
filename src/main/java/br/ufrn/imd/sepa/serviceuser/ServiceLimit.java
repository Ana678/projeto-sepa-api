package br.ufrn.imd.sepa.serviceuser;

import br.ufrn.imd.sepa.enums.AlertaLimite;
import br.ufrn.imd.sepa.enums.Desfecho;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;

/** Regra do limite de atendimento: 1 ano desde a primeira sessão, prorrogável uma vez por mais 1 ano. */
public final class ServiceLimit {

    /** A partir de quantos meses antes de completar 1 ano o caso entra no alerta "perto de 1 ano". */
    static final int NEAR_ONE_YEAR_MONTHS = 2;

    /** Desfechos que encerram o caso no SEPA. Encaminhamento não encerra: o usuário pode seguir aqui também. */
    private static final Set<Desfecho> CLOSING = EnumSet.of(Desfecho.DESISTENCIA, Desfecho.PERDA_DE_VAGA_POR_FALTAS,
            Desfecho.ENCERRADO_ALTA);

    private ServiceLimit() {
    }

    public static boolean closed(Desfecho outcome, Desfecho secondOutcome) {
        return CLOSING.contains(outcome) || CLOSING.contains(secondOutcome);
    }

    public static AlertaLimite status(LocalDate firstSession, boolean closed, boolean extended, LocalDate today) {
        if (firstSession == null) return AlertaLimite.SEM_ATENDIMENTO;
        if (closed) return AlertaLimite.ENCERRADO;
        LocalDate oneYear = firstSession.plusYears(1);
        if (!today.isBefore(firstSession.plusYears(2))) return AlertaLimite.PASSOU_DE_2_ANOS;
        if (extended) return AlertaLimite.EM_PRORROGACAO;
        if (!today.isBefore(oneYear)) return AlertaLimite.PASSOU_DE_1_ANO;
        if (!today.isBefore(oneYear.minusMonths(NEAR_ONE_YEAR_MONTHS))) return AlertaLimite.PERTO_DE_1_ANO;
        return AlertaLimite.NO_PRAZO;
    }

    /** Data em que o prazo atual vence: 1 ano, ou 2 anos se houve prorrogação. */
    public static LocalDate limitDate(LocalDate firstSession, boolean extended) {
        if (firstSession == null) return null;
        return firstSession.plusYears(extended ? 2 : 1);
    }
}
