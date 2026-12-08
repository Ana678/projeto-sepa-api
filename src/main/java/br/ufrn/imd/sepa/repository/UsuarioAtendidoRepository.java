package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.UsuarioAtendido;
import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UsuarioAtendidoRepository extends JpaRepository<UsuarioAtendido, UUID> {

    @EntityGraph(attributePaths = {"pessoa", "modalidades"})
    List<UsuarioAtendido> findAllByOrderByPessoaNomeAsc();

    /** Primeira sessão de cada usuário por modalidade, contando só fichas validadas. */
    interface ValidatedAttendance {
        UUID getUserId();

        ModalidadeTipo getModality();

        LocalDate getFirstSession();
    }

    @Query("""
            select l.usuario.id as userId, l.modalidade.tipo as modality, min(s.data) as firstSession
            from LinhaFicha l join l.sessoes s
            where l.ficha.status = br.ufrn.imd.sepa.enums.StatusFicha.VALIDADA
            group by l.usuario.id, l.modalidade.tipo
            """)
    List<ValidatedAttendance> findValidatedAttendance();
}
