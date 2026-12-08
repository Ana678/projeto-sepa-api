package br.ufrn.imd.sepa.notificacao;

import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.notificacao.dto.CaixaNotificacoesResponse;
import br.ufrn.imd.sepa.notificacao.dto.NotificacaoResponse;
import br.ufrn.imd.sepa.sessao.PessoaAtual;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notificacoes")
public class NotificacaoController {

    private final NotificacaoService service;

    public NotificacaoController(NotificacaoService service) {
        this.service = service;
    }

    @GetMapping
    public CaixaNotificacoesResponse listar(@PessoaAtual Pessoa pessoa) {
        return service.listar(pessoa);
    }

    @PatchMapping("/{id}/lida")
    public NotificacaoResponse marcarComoLida(
            @PessoaAtual Pessoa pessoa,
            @PathVariable UUID id
    ) {
        return service.marcarComoLida(pessoa, id);
    }
}
