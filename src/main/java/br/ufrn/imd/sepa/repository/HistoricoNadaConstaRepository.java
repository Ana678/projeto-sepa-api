package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.HistoricoNadaConsta;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HistoricoNadaConstaRepository extends JpaRepository<HistoricoNadaConsta, UUID> {

    List<HistoricoNadaConsta> findByPessoaIdOrderByAnoAsc(UUID pessoaId);

    Optional<HistoricoNadaConsta> findByPessoaIdAndAno(UUID pessoaId, Integer ano);
}
