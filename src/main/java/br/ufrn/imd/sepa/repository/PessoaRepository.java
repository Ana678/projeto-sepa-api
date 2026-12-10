package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.Pessoa;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface PessoaRepository extends JpaRepository<Pessoa, UUID> {

    List<Pessoa> findByPerfilIsNotNullOrderByPerfilAscNomeAsc();

    Optional<Pessoa> findByIdAndPerfilIsNotNull(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pessoa p where p.id = :id")
    Optional<Pessoa> findByIdForUpdate(UUID id);
}
