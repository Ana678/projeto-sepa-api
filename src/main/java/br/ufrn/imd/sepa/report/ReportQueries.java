package br.ufrn.imd.sepa.report;

import br.ufrn.imd.sepa.enums.StatusFicha;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Repository;

/** Consultas de leitura dos relatórios (UC10). Os números saem só de fichas validadas. */
@Repository
public class ReportQueries {

    private final EntityManager em;

    public ReportQueries(EntityManager em) {
        this.em = em;
    }

    public List<SessionRow> validatedSessions(LocalDate start, LocalDate end) {
        return em.createQuery("""
                        select new br.ufrn.imd.sepa.report.SessionRow(
                            s.data, u.id, p.cpf, l.modalidade.tipo, u.vinculoUFRN, u.curso, f.vinculo.tipo)
                        from SessaoFicha s join s.linhaFicha l join l.ficha f join l.usuario u join u.pessoa p
                        where f.status = :validated and s.data between :start and :end
                        """, SessionRow.class)
                .setParameter("validated", StatusFicha.VALIDADA)
                .setParameter("start", start)
                .setParameter("end", end)
                .getResultList();
    }

    public List<ActivityRow> activities(LocalDate start, LocalDate end) {
        return em.createQuery("""
                        select new br.ufrn.imd.sepa.report.ActivityRow(
                            a.data, a.categoria, a.participacoes, a.noEspacoSEPA, coalesce(pr.proprio, false), sp.nome)
                        from AtividadeColetiva a left join a.projeto pr left join a.supervisor sp
                        where a.data between :start and :end
                        """, ActivityRow.class)
                .setParameter("start", start)
                .setParameter("end", end)
                .getResultList();
    }

    /** Último mês com ficha validada até o fim do período: até onde os números chegam. */
    public LocalDate lastValidatedReference(LocalDate end) {
        return em.createQuery("""
                        select max(f.referencia) from FichaMensal f where f.status = :validated and f.referencia <= :end
                        """, LocalDate.class)
                .setParameter("validated", StatusFicha.VALIDADA)
                .setParameter("end", end)
                .getSingleResult();
    }

    /** Fichas dos meses do período que ainda não foram validadas e por isso ficam fora dos números. */
    public long pendingForms(LocalDate firstMonth, LocalDate end) {
        return em.createQuery("""
                        select count(f) from FichaMensal f
                        where f.status <> :validated and f.referencia between :firstMonth and :end
                        """, Long.class)
                .setParameter("validated", StatusFicha.VALIDADA)
                .setParameter("firstMonth", firstMonth)
                .setParameter("end", end)
                .getSingleResult();
    }
}
