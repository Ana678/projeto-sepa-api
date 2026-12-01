package br.ufrn.imd.sepa.sessao;

import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.enums.Perfil;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoint só de teste, para conferir o bloqueio por perfil. */
@RestController
class RotaSoRegistroController {

    @GetMapping("/api/teste/so-registro")
    @PerfisPermitidos({Perfil.REGISTRO, Perfil.GESTAO})
    String soRegistro(@PessoaAtual Pessoa pessoa) {
        return pessoa.getNome();
    }
}
