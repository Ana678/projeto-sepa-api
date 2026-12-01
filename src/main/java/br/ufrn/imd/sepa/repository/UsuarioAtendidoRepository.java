package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.UsuarioAtendido;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioAtendidoRepository extends JpaRepository<UsuarioAtendido, UUID> {

    @EntityGraph(attributePaths = {"pessoa", "modalidades"})
    List<UsuarioAtendido> findAllByOrderByPessoaNomeAsc();
}
