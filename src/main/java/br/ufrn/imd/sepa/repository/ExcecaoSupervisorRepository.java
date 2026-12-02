package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.ExcecaoSupervisor;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExcecaoSupervisorRepository extends JpaRepository<ExcecaoSupervisor, UUID> {

    Optional<ExcecaoSupervisor> findFirstByPessoaIdAndValidaAteGreaterThanEqualOrderByValidaAteDesc(UUID pessoaId, LocalDate data);
}
