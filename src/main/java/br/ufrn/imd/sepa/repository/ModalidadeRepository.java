package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.Modalidade;
import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ModalidadeRepository extends JpaRepository<Modalidade, UUID> {

    Optional<Modalidade> findByTipo(ModalidadeTipo tipo);
}
