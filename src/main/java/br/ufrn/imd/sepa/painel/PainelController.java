
package br.ufrn.imd.sepa.painel;

import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import br.ufrn.imd.sepa.painel.dto.PainelMesResponse;
import br.ufrn.imd.sepa.sessao.PerfisPermitidos;
import br.ufrn.imd.sepa.sessao.PessoaAtual;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/painel")
@PerfisPermitidos(Perfil.REGISTRO)
public class PainelController {

    private final PainelService service;

    public PainelController(PainelService service) {
        this.service = service;
    }

    @GetMapping("/{mes}")
    public PainelMesResponse consultar(
            @PessoaAtual Pessoa registro,
            @PathVariable String mes,
            @RequestParam(required = false) TipoVinculo vinculo
    ) {
        return service.consultar(mes, vinculo);
    }
}
