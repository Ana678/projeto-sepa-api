package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.SessaoFicha;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SessaoFichaRepository extends JpaRepository<SessaoFicha, UUID> {

    /** Sessões já declaradas nas fichas da pessoa, até a data informada, que ainda não têm prontuário. */
    @Query("""
            select s from SessaoFicha s
            where s.linhaFicha.ficha.vinculo.pessoa.id = :pessoaId
              and s.data <= :ate
              and not exists (select p.id from Prontuario p where p.sessao = s)
            order by s.data desc
            """)
    List<SessaoFicha> semProntuario(@Param("pessoaId") UUID pessoaId, @Param("ate") LocalDate ate);
}
