package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.Vinculo;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VinculoRepository extends JpaRepository<Vinculo, UUID> {

    List<Vinculo> findByPessoaIdOrderByDataInicioAsc(UUID pessoaId);

    List<Vinculo> findByPessoaIdInOrderByDataInicioAsc(Collection<UUID> pessoaIds);

    List<Vinculo> findBySupervisorIdOrderByPessoaNomeAsc(UUID supervisorId);
}
