package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.Pessoa;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PessoaRepository extends JpaRepository<Pessoa, UUID> {

    List<Pessoa> findByPerfilIsNotNullOrderByPerfilAscNomeAsc();

    Optional<Pessoa> findByIdAndPerfilIsNotNull(UUID id);
}
