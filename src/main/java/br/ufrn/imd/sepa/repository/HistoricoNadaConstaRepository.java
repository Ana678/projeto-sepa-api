package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.HistoricoNadaConsta;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HistoricoNadaConstaRepository extends JpaRepository<HistoricoNadaConsta, UUID> {
    List<HistoricoNadaConsta> findByPessoaIdOrderByAnoDesc(UUID pessoaId);

    List<HistoricoNadaConsta> findByPessoaIdInOrderByAnoDesc(List<UUID> pessoaIds);
}
