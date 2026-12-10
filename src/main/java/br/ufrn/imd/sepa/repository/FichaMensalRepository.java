package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.FichaMensal;
import br.ufrn.imd.sepa.enums.StatusFicha;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FichaMensalRepository extends JpaRepository<FichaMensal, UUID> {

    Optional<FichaMensal> findByVinculoIdAndReferencia(UUID vinculoId, LocalDate referencia);

    List<FichaMensal> findByVinculoIdInAndReferenciaIn(List<UUID> vinculoIds, List<LocalDate> referencias);

    List<FichaMensal> findByVinculoPessoaIdOrderByReferenciaDesc(UUID pessoaId);

    List<FichaMensal> findByVinculoSupervisorIdAndStatusOrderByEnviadaEmAsc(UUID supervisorId, StatusFicha status);

    List<FichaMensal> findByVinculoSupervisorIdAndReferencia(UUID supervisorId, LocalDate referencia);

    List<FichaMensal> findByReferencia(LocalDate referencia);
}
