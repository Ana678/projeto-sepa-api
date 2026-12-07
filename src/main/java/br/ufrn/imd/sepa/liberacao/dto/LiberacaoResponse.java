package br.ufrn.imd.sepa.liberacao.dto;

import br.ufrn.imd.sepa.enums.SituacaoLiberacao;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record LiberacaoResponse(
        UUID pessoaId,
        String nome,
        SituacaoLiberacao situacao,
        String orientacao,
        LocalDateTime ultimaRetirada,
        LocalDate prazoRegularizacao,
        boolean declarouAtendimento,
        List<VinculoSituacao> vinculos
) {

    public record VinculoSituacao(
            UUID vinculoId,
            String projeto,
            SituacaoLiberacao situacao
    ) {
    }
}
