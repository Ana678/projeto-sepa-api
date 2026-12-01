package br.ufrn.imd.sepa.sessao;

import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.repository.PessoaRepository;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sessao")
public class SessaoController {

    private final PessoaRepository pessoas;

    public SessaoController(PessoaRepository pessoas) {
        this.pessoas = pessoas;
    }

    @GetMapping("/pessoas")
    public List<PessoaResumo> pessoasSelecionaveis() {
        return pessoas.findByPerfilIsNotNullOrderByPerfilAscNomeAsc().stream().map(PessoaResumo::de).toList();
    }

    @GetMapping
    public PessoaResumo atual(@PessoaAtual Pessoa pessoa) {
        return PessoaResumo.de(pessoa);
    }
}
