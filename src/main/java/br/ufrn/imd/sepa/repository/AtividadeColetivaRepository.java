package br.ufrn.imd.sepa.repository;

import br.ufrn.imd.sepa.entity.AtividadeColetiva;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AtividadeColetivaRepository extends JpaRepository<AtividadeColetiva, UUID> {

    @EntityGraph(attributePaths = {"projeto", "supervisor", "presentes"})
    List<AtividadeColetiva> findByDataBetweenOrderByDataDescTituloAsc(LocalDate start, LocalDate end);
}
