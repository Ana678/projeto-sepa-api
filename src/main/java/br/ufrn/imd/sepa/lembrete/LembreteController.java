package br.ufrn.imd.sepa.lembrete;

import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.lembrete.dto.LembreteRequest;
import br.ufrn.imd.sepa.lembrete.dto.LembreteResponse;
import br.ufrn.imd.sepa.sessao.PerfisPermitidos;
import br.ufrn.imd.sepa.sessao.PessoaAtual;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/lembretes")
@PerfisPermitidos({Perfil.REGISTRO, Perfil.SUPERVISOR})
public class LembreteController {

    private final LembreteService service;

    public LembreteController(LembreteService service) {
        this.service = service;
    }

    @PostMapping
    public LembreteResponse cobrar(
            @PessoaAtual Pessoa solicitante,
            @Valid @RequestBody LembreteRequest request
    ) {
        return service.cobrar(solicitante, request);
    }
}
