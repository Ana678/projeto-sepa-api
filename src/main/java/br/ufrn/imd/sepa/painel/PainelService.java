package br.ufrn.imd.sepa.painel;

import br.ufrn.imd.sepa.entity.FichaMensal;
import br.ufrn.imd.sepa.entity.Vinculo;
import br.ufrn.imd.sepa.enums.StatusFicha;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import br.ufrn.imd.sepa.monthlyform.MonthlyFormService;
import br.ufrn.imd.sepa.monthlyform.ReferenceMonth;
import br.ufrn.imd.sepa.painel.dto.PainelMesResponse;
import br.ufrn.imd.sepa.painel.dto.PainelMesResponse.Item;
import br.ufrn.imd.sepa.painel.dto.PainelMesResponse.Resumo;
import br.ufrn.imd.sepa.painel.dto.PainelMesResponse.Situacao;
import br.ufrn.imd.sepa.repository.FichaMensalRepository;
import br.ufrn.imd.sepa.repository.VinculoRepository;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PainelService {

    private final VinculoRepository vinculos;
    private final FichaMensalRepository fichas;

    public PainelService(VinculoRepository vinculos, FichaMensalRepository fichas) {
        this.vinculos = vinculos;
        this.fichas = fichas;
    }

    @Transactional(readOnly = true)
    public PainelMesResponse consultar(String mes, TipoVinculo filtroVinculo) {
        YearMonth referencia;

        try {
            referencia = ReferenceMonth.parse(mes);
        } catch (DateTimeParseException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Referência inválida. Utilize o formato AAAA-MM."
            );
        }

        Map<UUID, FichaMensal> fichasPorVinculo = fichas
                .findByReferencia(ReferenceMonth.firstDay(referencia))
                .stream()
                .collect(Collectors.toMap(
                        ficha -> ficha.getVinculo().getId(),
                        Function.identity()
                ));

        List<Item> itens = vinculos.findAll()
                .stream()
                .filter(vinculo -> MonthlyFormService.activeIn(vinculo, referencia))
                .filter(vinculo -> filtroVinculo == null
                        || vinculo.getTipo() == filtroVinculo)
                .sorted(Comparator
                        .comparing((Vinculo v) -> v.getPessoa().getNome())
                        .thenComparing(Vinculo::getTipo))
                .map(vinculo -> montarItem(
                        vinculo,
                        fichasPorVinculo.get(vinculo.getId())
                ))
                .toList();

        long naoIniciadas = contar(itens, Situacao.NAO_INICIADA);
        long rascunhos = contar(itens, Situacao.RASCUNHO);
        long enviadas = contar(itens, Situacao.ENVIADA);
        long validadas = contar(itens, Situacao.VALIDADA);

        Resumo resumo = new Resumo(
                itens.size(),
                naoIniciadas,
                rascunhos,
                enviadas,
                validadas
        );

        return new PainelMesResponse(
                ReferenceMonth.format(referencia),
                resumo,
                itens
        );
    }

    private Item montarItem(Vinculo vinculo, FichaMensal ficha) {
        Situacao situacao = determinarSituacao(ficha);

        return new Item(
                vinculo.getId(),
                vinculo.getPessoa().getId(),
                vinculo.getPessoa().getNome(),
                vinculo.getTipo(),
                vinculo.getProjeto(),
                vinculo.getSupervisor() == null
                        ? null
                        : vinculo.getSupervisor().getNome(),
                situacao,
                ficha == null ? null : ficha.getEnviadaEm(),
                contarSessoes(ficha)
        );
    }

    private Situacao determinarSituacao(FichaMensal ficha) {
        if (ficha == null) {
            return Situacao.NAO_INICIADA;
        }

        StatusFicha status = ficha.getStatus();

        return switch (status) {
            case RASCUNHO, ATRASADA -> Situacao.RASCUNHO;
            case AGUARDANDO_SUPERVISOR, DEVOLVIDA -> Situacao.ENVIADA;
            case VALIDADA -> Situacao.VALIDADA;
        };
    }

    private int contarSessoes(FichaMensal ficha) {
        if (ficha == null || ficha.getLinhas() == null) {
            return 0;
        }

        return ficha.getLinhas()
                .stream()
                .mapToInt(linha -> linha.getSessoes() == null
                        ? 0
                        : linha.getSessoes().size())
                .sum();
    }

    private long contar(List<Item> itens, Situacao situacao) {
        return itens.stream()
                .filter(item -> item.situacao() == situacao)
                .count();
    }
}
