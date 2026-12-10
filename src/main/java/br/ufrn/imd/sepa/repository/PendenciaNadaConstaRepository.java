package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.PendenciaNadaConsta;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PendenciaNadaConstaRepository extends JpaRepository<PendenciaNadaConsta, UUID> {
}
