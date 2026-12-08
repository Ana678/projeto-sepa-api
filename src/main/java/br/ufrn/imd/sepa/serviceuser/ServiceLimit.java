package br.ufrn.imd.sepa.serviceuser;

import br.ufrn.imd.sepa.enums.AlertaLimite;
import br.ufrn.imd.sepa.enums.Desfecho;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;

/** Regra do limite de atendimento: 1 ano desde a primeira sessão; passar de 2 anos é o limite máximo. */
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

    public static AlertaLimite status(LocalDate firstSession, boolean closed, LocalDate today) {
        if (firstSession == null) return AlertaLimite.SEM_ATENDIMENTO;
        if (closed) return AlertaLimite.ENCERRADO;
        LocalDate oneYear = firstSession.plusYears(1);
        if (!today.isBefore(firstSession.plusYears(2))) return AlertaLimite.PASSOU_DE_2_ANOS;
        if (!today.isBefore(oneYear)) return AlertaLimite.PASSOU_DE_1_ANO;
        if (!today.isBefore(oneYear.minusMonths(NEAR_ONE_YEAR_MONTHS))) return AlertaLimite.PERTO_DE_1_ANO;
        return AlertaLimite.NO_PRAZO;
    }

    /** Data em que o prazo vence: 1 ano após a primeira sessão. */
    public static LocalDate limitDate(LocalDate firstSession) {
        if (firstSession == null) return null;
        return firstSession.plusYears(1);
    }
}
