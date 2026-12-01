package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.FichaMensal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FichaMensalRepository extends JpaRepository<FichaMensal, UUID> {

    Optional<FichaMensal> findByVinculoIdAndReferencia(UUID vinculoId, LocalDate referencia);

    List<FichaMensal> findByVinculoPessoaIdOrderByReferenciaDesc(UUID pessoaId);
}
