package br.ufrn.imd.sepa.serviceuser.dto;

import br.ufrn.imd.sepa.enums.AlertaLimite;
import br.ufrn.imd.sepa.enums.Desfecho;
import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import br.ufrn.imd.sepa.enums.VinculoUFRN;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Um registro por usuário atendido, com todas as modalidades (UC07). */
public record ServiceUserCase(UUID id, String name, VinculoUFRN ufrnLink, String course, List<ModalidadeTipo> modalities,
        LocalDate firstSession, Long monthsInService, AlertaLimite limit, LocalDate limitDate, Desfecho outcome,
        Desfecho secondOutcome, Extension extension) {

    public record Extension(String authorizedBy, LocalDate authorizedOn, String reason, String registeredBy,
            LocalDateTime registeredAt) {
    }
}
