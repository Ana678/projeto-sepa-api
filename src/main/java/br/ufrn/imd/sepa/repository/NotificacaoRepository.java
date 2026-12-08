package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.Notificacao;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificacaoRepository extends JpaRepository<Notificacao, UUID> {

    List<Notificacao> findTop30ByDestinatarioIdOrderByCriadaEmDesc(UUID destinatarioId);

    long countByDestinatarioIdAndLidaEmIsNull(UUID destinatarioId);

    Optional<Notificacao> findByIdAndDestinatarioId(UUID id, UUID destinatarioId);

    boolean existsByChaveAutomatica(String chaveAutomatica);
}
