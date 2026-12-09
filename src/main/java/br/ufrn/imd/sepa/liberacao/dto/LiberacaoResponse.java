package br.ufrn.imd.sepa.liberacao.dto;

import br.ufrn.imd.sepa.enums.SituacaoLiberacao;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Os campos ligados às retiradas e às fichas ficam nulos (e fora do JSON)
 * para a recepção, que só pode ver nome, vínculo e situação.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LiberacaoResponse(
        UUID pessoaId,
        String nome,
        SituacaoLiberacao situacao,
        String orientacao,
        LocalDateTime ultimaRetirada,
        LocalDate prazoRegularizacao,
        Boolean declarouAtendimento,
        List<VinculoSituacao> vinculos
) {

    public record VinculoSituacao(
            UUID vinculoId,
            TipoVinculo tipo,
            String projeto,
            SituacaoLiberacao situacao
    ) {
    }

    public LiberacaoResponse paraRecepcao() {
        return new LiberacaoResponse(pessoaId, nome, situacao, orientacao, null, null, null, vinculos);
    }
}
