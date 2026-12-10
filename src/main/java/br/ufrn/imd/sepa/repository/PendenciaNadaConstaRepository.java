package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.PendenciaNadaConsta;
import br.ufrn.imd.sepa.enums.StatusPendencia;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PendenciaNadaConstaRepository extends JpaRepository<PendenciaNadaConsta, UUID> {
    long countByHistoricoVinculoHistoricoPessoaIdAndStatus(UUID pessoaId, StatusPendencia status);

    interface OpenCount {
        UUID getPessoaId();
        long getTotal();
    }

    @Query("""
            select p.historicoVinculo.historico.pessoa.id as pessoaId, count(p) as total
            from PendenciaNadaConsta p
            where p.historicoVinculo.historico.pessoa.id in :pessoaIds
              and p.status = :status
            group by p.historicoVinculo.historico.pessoa.id
            """)
    List<OpenCount> countByPessoaIdsAndStatus(List<UUID> pessoaIds, StatusPendencia status);
}
