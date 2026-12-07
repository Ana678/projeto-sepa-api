package br.ufrn.imd.sepa.lembrete;

import br.ufrn.imd.sepa.entity.FichaMensal;
import br.ufrn.imd.sepa.entity.Notificacao;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.Vinculo;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.enums.StatusFicha;
import br.ufrn.imd.sepa.lembrete.dto.LembreteRequest;
import br.ufrn.imd.sepa.lembrete.dto.LembreteResponse;
import br.ufrn.imd.sepa.monthlyform.MonthlyFormService;
import br.ufrn.imd.sepa.monthlyform.ReferenceMonth;
import br.ufrn.imd.sepa.repository.FichaMensalRepository;
import br.ufrn.imd.sepa.repository.NotificacaoRepository;
import br.ufrn.imd.sepa.repository.VinculoRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LembreteService {

    private final VinculoRepository vinculos;
    private final FichaMensalRepository fichas;
    private final NotificacaoRepository notificacoes;
    private final Clock clock;

    public LembreteService(
            VinculoRepository vinculos,
            FichaMensalRepository fichas,
            NotificacaoRepository notificacoes,
            Clock clock
    ) {
        this.vinculos = vinculos;
        this.fichas = fichas;
        this.notificacoes = notificacoes;
        this.clock = clock;
    }

    @Transactional
    public LembreteResponse cobrar(Pessoa solicitante, LembreteRequest request) {
        YearMonth referencia = parseReference(request.referencia());

        if (referencia.isAfter(ReferenceMonth.current(LocalDate.now(clock)))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Não é possível cobrar uma referência futura.");
        }

        Set<UUID> selecionados = request.vinculoIds() == null
                ? Set.of()
                : new HashSet<>(request.vinculoIds());

        List<Vinculo> elegiveis = vinculos.findAll().stream()
                .filter(v -> MonthlyFormService.activeIn(v, referencia))
                .filter(v -> solicitante.getPerfil() == Perfil.REGISTRO
                        || (v.getSupervisor() != null
                        && v.getSupervisor().getId().equals(solicitante.getId())))
                .filter(v -> selecionados.isEmpty() || selecionados.contains(v.getId()))
                .toList();

        return criarLembretes(elegiveis, referencia, false);
    }

    @Transactional
    public LembreteResponse cobrarAutomaticamente() {
        YearMonth referencia = ReferenceMonth.current(LocalDate.now(clock));

        List<Vinculo> elegiveis = vinculos.findAll().stream()
                .filter(v -> MonthlyFormService.activeIn(v, referencia))
                .toList();

        return criarLembretes(elegiveis, referencia, true);
    }

    private LembreteResponse criarLembretes(
            List<Vinculo> elegiveis,
            YearMonth referencia,
            boolean automatico
    ) {
        Map<UUID, FichaMensal> fichasPorVinculo = fichas
                .findByReferencia(ReferenceMonth.firstDay(referencia))
                .stream()
                .collect(Collectors.toMap(
                        f -> f.getVinculo().getId(),
                        f -> f
                ));

        List<String> destinatarios = new ArrayList<>();
        int ignorados = 0;

        for (Vinculo vinculo : elegiveis) {
            FichaMensal ficha = fichasPorVinculo.get(vinculo.getId());

            if (!estaPendente(ficha)) {
                ignorados++;
                continue;
            }

            String chave = automatico
                    ? "LEMBRETE:" + ReferenceMonth.format(referencia) + ":" + vinculo.getId()
                    : null;

            if (automatico && notificacoes.existsByChaveAutomatica(chave)) {
                ignorados++;
                continue;
            }

            Notificacao notificacao = new Notificacao();
            notificacao.setDestinatario(vinculo.getPessoa());
            notificacao.setVinculo(vinculo);
            notificacao.setReferencia(ReferenceMonth.format(referencia));
            notificacao.setTitulo("Ficha mensal pendente");
            notificacao.setMensagem(mensagem(ficha, referencia));
            notificacao.setChaveAutomatica(chave);
            notificacoes.save(notificacao);

            destinatarios.add(vinculo.getPessoa().getNome());
        }

        return new LembreteResponse(
                destinatarios.size(),
                ignorados,
                destinatarios
        );
    }

    private boolean estaPendente(FichaMensal ficha) {
        return ficha == null
                || ficha.getStatus() == StatusFicha.RASCUNHO
                || ficha.getStatus() == StatusFicha.ATRASADA
                || ficha.getStatus() == StatusFicha.DEVOLVIDA;
    }

    private String mensagem(FichaMensal ficha, YearMonth referencia) {
        String mes = ReferenceMonth.label(referencia);

        if (ficha != null && ficha.getStatus() == StatusFicha.DEVOLVIDA) {
            return "Sua ficha de " + mes
                    + " foi devolvida para correção e ainda aguarda reenvio. Acesse Minhas fichas para regularizar.";
        }

        return "Sua ficha mensal de " + mes
                + " ainda não foi enviada. Acesse Minhas fichas para concluir o envio até o prazo.";
    }

    private YearMonth parseReference(String value) {
        try {
            return ReferenceMonth.parse(value);
        } catch (Exception exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Referência inválida. Utilize o formato AAAA-MM."
            );
        }
    }
}
