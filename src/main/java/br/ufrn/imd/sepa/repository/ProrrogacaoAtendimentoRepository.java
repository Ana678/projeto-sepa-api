package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.ProrrogacaoAtendimento;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProrrogacaoAtendimentoRepository extends JpaRepository<ProrrogacaoAtendimento, UUID> {

    @Override
    @EntityGraph(attributePaths = {"usuario", "registradaPor"})
    List<ProrrogacaoAtendimento> findAll();

    Optional<ProrrogacaoAtendimento> findByUsuarioId(UUID usuarioId);
}
