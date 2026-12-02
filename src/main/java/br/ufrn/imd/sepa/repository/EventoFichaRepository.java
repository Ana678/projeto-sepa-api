package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.EventoFicha;
import br.ufrn.imd.sepa.enums.TipoEventoFicha;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventoFichaRepository extends JpaRepository<EventoFicha, UUID> {

    Optional<EventoFicha> findFirstByFichaIdAndTipoOrderByOcorridoEmDesc(UUID fichaId, TipoEventoFicha tipo);

    List<EventoFicha> findByFichaIdOrderByOcorridoEmAsc(UUID fichaId);
}
