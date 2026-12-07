package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.RetiradaChave;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RetiradaChaveRepository extends JpaRepository<RetiradaChave, UUID> {

    Optional<RetiradaChave> findFirstByPessoaIdOrderByRetiradaEmDesc(UUID pessoaId);

    List<RetiradaChave> findAllByOrderByRetiradaEmDesc();
}
