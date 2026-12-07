package br.ufrn.imd.sepa.notificacao;

import br.ufrn.imd.sepa.entity.Notificacao;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.notificacao.dto.CaixaNotificacoesResponse;
import br.ufrn.imd.sepa.notificacao.dto.NotificacaoResponse;
import br.ufrn.imd.sepa.repository.NotificacaoRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NotificacaoService {

    private final NotificacaoRepository notificacoes;
    private final Clock clock;

    public NotificacaoService(NotificacaoRepository notificacoes, Clock clock) {
        this.notificacoes = notificacoes;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public CaixaNotificacoesResponse listar(Pessoa pessoa) {
        return new CaixaNotificacoesResponse(
                notificacoes.findTop30ByDestinatarioIdOrderByCriadaEmDesc(pessoa.getId())
                        .stream()
                        .map(this::toResponse)
                        .toList(),
                notificacoes.countByDestinatarioIdAndLidaEmIsNull(pessoa.getId())
        );
    }

    @Transactional
    public NotificacaoResponse marcarComoLida(Pessoa pessoa, UUID id) {
        Notificacao notificacao = notificacoes.findByIdAndDestinatarioId(id, pessoa.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notificação não encontrada."));

        if (notificacao.getLidaEm() == null) {
            notificacao.setLidaEm(LocalDateTime.now(clock));
        }

        return toResponse(notificacao);
    }

    private NotificacaoResponse toResponse(Notificacao notificacao) {
        return new NotificacaoResponse(
                notificacao.getId(),
                notificacao.getTitulo(),
                notificacao.getMensagem(),
                notificacao.getReferencia(),
                notificacao.getCriadaEm(),
                notificacao.getLidaEm()
        );
    }
}
