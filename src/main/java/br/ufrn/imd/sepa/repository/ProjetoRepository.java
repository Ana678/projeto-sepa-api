package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.Projeto;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjetoRepository extends JpaRepository<Projeto, UUID> {

    List<Projeto> findAllByOrderByNomeAsc();

    Optional<Projeto> findByNome(String nome);
}
