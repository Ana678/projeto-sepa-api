package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.MudancaSituacao;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MudancaSituacaoRepository extends JpaRepository<MudancaSituacao, UUID> {

    /** Da mais recente para a mais antiga. */
    @EntityGraph(attributePaths = "registradaPor")
    List<MudancaSituacao> findByUsuarioIdOrderByDataDescRegistradaEmDesc(UUID usuarioId);

    Optional<MudancaSituacao> findFirstByUsuarioIdOrderByDataDescRegistradaEmDesc(UUID usuarioId);
}
