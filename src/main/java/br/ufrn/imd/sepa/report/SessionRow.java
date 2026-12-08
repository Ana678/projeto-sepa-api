package br.ufrn.imd.sepa.report;

import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import br.ufrn.imd.sepa.enums.VinculoUFRN;
import java.time.LocalDate;
import java.util.UUID;

/** Uma sessão de ficha validada, com o que os quadros precisam do usuário e de quem atendeu. */
public record SessionRow(LocalDate date, UUID userId, String cpf, ModalidadeTipo modality, VinculoUFRN ufrnLink,
        String course, TipoVinculo practitionerLink) {

    /** Usuário sem duplicidade: o mesmo CPF conta uma vez, mesmo com mais de um cadastro. */
    public String uniqueKey() {
        return cpf != null && !cpf.isBlank() ? cpf.replaceAll("\\D", "") : userId.toString();
    }
}
