package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.Prontuario;
import br.ufrn.imd.sepa.enums.StatusProntuario;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProntuarioRepository extends JpaRepository<Prontuario, UUID> {

    /** Prontuários escritos pela pessoa (dona do vínculo da ficha). */
    List<Prontuario> findBySessaoLinhaFichaFichaVinculoPessoaIdOrderBySessaoDataDesc(UUID pessoaId);

    /** Prontuários dos vínculos que a pessoa supervisiona, fora os que estão no status informado. */
    List<Prontuario> findBySessaoLinhaFichaFichaVinculoSupervisorIdAndStatusNotOrderBySessaoDataDesc(UUID supervisorId,
            StatusProntuario status);
}
