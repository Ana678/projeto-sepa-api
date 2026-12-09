package br.ufrn.imd.sepa.liberacao;

import br.ufrn.imd.sepa.business.PermissionResult;
import br.ufrn.imd.sepa.business.PermissionRule;
import br.ufrn.imd.sepa.entity.ExcecaoSupervisor;
import br.ufrn.imd.sepa.entity.FichaMensal;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.RetiradaChave;
import br.ufrn.imd.sepa.entity.SessaoFicha;
import br.ufrn.imd.sepa.entity.Vinculo;
import br.ufrn.imd.sepa.enums.SituacaoLiberacao;
import br.ufrn.imd.sepa.liberacao.dto.LiberacaoResponse;
import br.ufrn.imd.sepa.liberacao.dto.RetiradaChaveResponse;
import br.ufrn.imd.sepa.monthlyform.ReferenceMonth;
import br.ufrn.imd.sepa.repository.ExcecaoSupervisorRepository;
import br.ufrn.imd.sepa.repository.FichaMensalRepository;
import br.ufrn.imd.sepa.repository.PessoaRepository;
import br.ufrn.imd.sepa.repository.RetiradaChaveRepository;
import br.ufrn.imd.sepa.repository.VinculoRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LiberacaoService {

    private final PessoaRepository pessoas;
    private final VinculoRepository vinculos;
    private final FichaMensalRepository fichas;
    private final ExcecaoSupervisorRepository excecoes;
    private final RetiradaChaveRepository retiradas;
    private final PermissionRule permissionRule;
    private final Clock clock;

    public LiberacaoService(
            PessoaRepository pessoas,
            VinculoRepository vinculos,
            FichaMensalRepository fichas,
            ExcecaoSupervisorRepository excecoes,
            RetiradaChaveRepository retiradas,
            PermissionRule permissionRule,
            Clock clock) {
        this.pessoas = pessoas;
        this.vinculos = vinculos;
        this.fichas = fichas;
        this.excecoes = excecoes;
        this.retiradas = retiradas;
        this.permissionRule = permissionRule;
        this.clock = clock;
    }

    /**
     * Lista as pessoas com vínculo ativo e calcula a situação individual,
     * considerando todos os vínculos ativos da pessoa.
     */
    @Transactional(readOnly = true)
    public List<LiberacaoResponse> listar() {
        LocalDate hoje = LocalDate.now(clock);

        Map<UUID, Pessoa> pessoasAtivas = vinculos.findAll().stream()
                .filter(vinculo -> vinculoAtivo(vinculo, hoje))
                .map(Vinculo::getPessoa)
                .collect(Collectors.toMap(
                        Pessoa::getId,
                        pessoa -> pessoa,
                        (primeira, segunda) -> primeira,
                        LinkedHashMap::new));

        return pessoasAtivas.values().stream()
                .map(pessoa -> avaliarPessoa(pessoa, hoje))
                .sorted(Comparator.comparing(LiberacaoResponse::nome, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Transactional(readOnly = true)
    public LiberacaoResponse buscar(UUID pessoaId) {
        Pessoa pessoa = pessoas.findById(pessoaId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Pessoa não encontrada."));

        return avaliarPessoa(pessoa, LocalDate.now(clock));
    }

    /**
     * Simula a integração com o módulo de reserva de salas:
     * recebe somente a pessoa e registra a data/hora do servidor.
     */
    @Transactional
    public RetiradaChaveResponse registrarRetirada(UUID pessoaId) {
        Pessoa pessoa = pessoas.findById(pessoaId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Pessoa não encontrada."));

        LocalDateTime agora = LocalDateTime.now(clock);
        LocalDate hoje = agora.toLocalDate();

        List<Vinculo> vinculosAtivos = vinculos.findByPessoaIdOrderByDataInicioAsc(pessoaId)
                .stream()
                .filter(vinculo -> vinculoAtivo(vinculo, hoje))
                .toList();

        if (vinculosAtivos.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A pessoa não possui vínculo ativo e não pode retirar a chave.");
        }

        LiberacaoResponse situacaoAtual = avaliarPessoa(pessoa, hoje);

        if (!permiteRetirada(situacaoAtual.situacao())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    situacaoAtual.orientacao());
        }

        RetiradaChave retirada = new RetiradaChave();
        retirada.setPessoa(pessoa);
        retirada.setRetiradaEm(agora);
        retirada.setBloqueada(false);
        retirada.setVerificadaEm(agora);

        retirada = retiradas.save(retirada);

        return new RetiradaChaveResponse(
                retirada.getId(),
                pessoa.getId(),
                pessoa.getNome(),
                retirada.getRetiradaEm(),
                retirada.getRetiradaEm().plusDays(PermissionRule.REGULARIZATION_PERIOD_DAYS),
                retirada.isBloqueada());
    }

    /**
     * Executa diariamente à meia-noite no fuso de São Paulo.
     * Recalcula o bloqueio da retirada mais recente de cada pessoa.
     */
    @Transactional
    @Scheduled(cron = "0 0 0 * * *", zone = "America/Sao_Paulo")
    public void recalcularBloqueiosDiarios() {
        LocalDate hoje = LocalDate.now(clock);
        LocalDateTime agora = LocalDateTime.now(clock);

        Set<UUID> pessoasProcessadas = new java.util.HashSet<>();
        List<RetiradaChave> historico = retiradas.findAllByOrderByRetiradaEmDesc();

        for (RetiradaChave retirada : historico) {
            UUID pessoaId = retirada.getPessoa().getId();

            // A consulta já vem ordenada da mais recente para a mais antiga.
            if (!pessoasProcessadas.add(pessoaId)) {
                continue;
            }

            LiberacaoResponse situacao = avaliarPessoa(retirada.getPessoa(), hoje);

            retirada.setBloqueada(!permiteRetirada(situacao.situacao()));
            retirada.setVerificadaEm(agora);
        }

        retiradas.saveAll(historico);
    }

    private LiberacaoResponse avaliarPessoa(Pessoa pessoa, LocalDate hoje) {
        List<Vinculo> vinculosAtivos = vinculos.findByPessoaIdOrderByDataInicioAsc(pessoa.getId())
                .stream()
                .filter(vinculo -> vinculoAtivo(vinculo, hoje))
                .toList();

        YearMonth referencia = referenciaDaJanela(hoje);
        LocalDate referenciaDate = ReferenceMonth.firstDay(referencia);

        List<LiberacaoResponse.VinculoSituacao> situacoesVinculos = new ArrayList<>();

        boolean possuiPendenciaDeFicha = false;
        SituacaoLiberacao piorSituacao = SituacaoLiberacao.LIBERADO;

        for (Vinculo vinculo : vinculosAtivos) {
            Optional<FichaMensal> ficha = fichas.findByVinculoIdAndReferencia(
                    vinculo.getId(), referenciaDate);

            SituacaoLiberacao situacaoVinculo = situacaoDaFicha(ficha.orElse(null));

            if (situacaoVinculo == SituacaoLiberacao.AGUARDANDO
                    || situacaoVinculo == SituacaoLiberacao.BLOQUEADO) {
                possuiPendenciaDeFicha = true;
            }

            if (severidade(situacaoVinculo) > severidade(piorSituacao)) {
                piorSituacao = situacaoVinculo;
            }

            situacoesVinculos.add(new LiberacaoResponse.VinculoSituacao(
                    vinculo.getId(),
                    vinculo.getTipo(),
                    vinculo.getProjeto(),
                    situacaoVinculo));
        }

        Optional<RetiradaChave> ultimaRetirada = retiradas
                .findFirstByPessoaIdOrderByRetiradaEmDesc(pessoa.getId());

        LocalDate dataRetirada = ultimaRetirada
                .map(retirada -> retirada.getRetiradaEm().toLocalDate())
                .orElse(null);

        boolean declarouAtendimento = dataRetirada != null
                && possuiDeclaracaoNaData(pessoa.getId(), dataRetirada);

        LocalDate dataRegularizacao = declarouAtendimento ? dataRetirada : null;

        List<ExcecaoSupervisor> excecoesValidas = excecoes
                .findFirstByPessoaIdAndValidaAteGreaterThanEqualOrderByValidaAteDesc(
                        pessoa.getId(), hoje)
                .map(List::of)
                .orElseGet(List::of);

        PermissionResult resultadoRegra = permissionRule.evaluate(
                pessoa,
                vinculosAtivos,
                possuiPendenciaDeFicha,
                dataRetirada,
                dataRegularizacao,
                excecoesValidas,
                hoje);

        boolean prazoVencido = dataRetirada != null
                && dataRegularizacao == null
                && hoje.isAfter(dataRetirada.plusDays(PermissionRule.REGULARIZATION_PERIOD_DAYS));

        boolean possuiExcecaoValida = !excecoesValidas.isEmpty();

        SituacaoLiberacao situacaoFinal;

        if (possuiExcecaoValida
                && (possuiPendenciaDeFicha || prazoVencido || !resultadoRegra.allowed())) {
            situacaoFinal = SituacaoLiberacao.EXCECAO;
        } else if (piorSituacao == SituacaoLiberacao.BLOQUEADO) {
            situacaoFinal = SituacaoLiberacao.BLOQUEADO;
        } else if (piorSituacao == SituacaoLiberacao.AGUARDANDO) {
            situacaoFinal = SituacaoLiberacao.AGUARDANDO;
        } else if (!resultadoRegra.allowed()) {
            situacaoFinal = SituacaoLiberacao.BLOQUEADO;
        } else {
            situacaoFinal = SituacaoLiberacao.LIBERADO;
        }

        LocalDateTime ultimaRetiradaEm = ultimaRetirada
                .map(RetiradaChave::getRetiradaEm)
                .orElse(null);

        LocalDate prazoRegularizacao = dataRetirada == null
                ? null
                : dataRetirada.plusDays(PermissionRule.REGULARIZATION_PERIOD_DAYS);

        return new LiberacaoResponse(
                pessoa.getId(),
                pessoa.getNome(),
                situacaoFinal,
                orientacao(situacaoFinal),
                ultimaRetiradaEm,
                prazoRegularizacao,
                declarouAtendimento,
                situacoesVinculos);
    }

    /**
     * O período de permissão vai do dia 15 ao dia 15:
     * até o dia 15, considera a ficha do mês anterior;
     * a partir do dia 16, considera a ficha do mês atual.
     */
    private static YearMonth referenciaDaJanela(LocalDate hoje) {
        YearMonth mesAtual = YearMonth.from(hoje);

        return hoje.getDayOfMonth() <= 15
                ? mesAtual.minusMonths(1)
                : mesAtual;
    }

    private static SituacaoLiberacao situacaoDaFicha(FichaMensal ficha) {
        if (ficha == null || ficha.getStatus() == null) {
            return SituacaoLiberacao.LIBERADO;
        }

        return switch (ficha.getStatus()) {
            case DEVOLVIDA -> SituacaoLiberacao.BLOQUEADO;
            case AGUARDANDO_SUPERVISOR -> SituacaoLiberacao.AGUARDANDO;
            case RASCUNHO, VALIDADA, ATRASADA -> SituacaoLiberacao.LIBERADO;
        };
    }

    /**
     * A declaração é identificada pela existência de uma sessão na data
     * da retirada da chave. Não exige prontuário preenchido: o lançamento
     * da sessão no rascunho já conta como declaração.
     */
    private boolean possuiDeclaracaoNaData(UUID pessoaId, LocalDate data) {
        return fichas.findByVinculoPessoaIdOrderByReferenciaDesc(pessoaId).stream()
                .filter(ficha -> ficha.getLinhas() != null)
                .flatMap(ficha -> ficha.getLinhas().stream())
                .filter(linha -> linha.getSessoes() != null)
                .flatMap(linha -> linha.getSessoes().stream())
                .map(SessaoFicha::getData)
                .anyMatch(data::equals);
    }

    private static boolean vinculoAtivo(Vinculo vinculo, LocalDate hoje) {
        return vinculo.getDataInicio() != null
                && !vinculo.getDataInicio().isAfter(hoje)
                && (vinculo.getDataFim() == null || !vinculo.getDataFim().isBefore(hoje));
    }

    private static int severidade(SituacaoLiberacao situacao) {
        return switch (situacao) {
            case LIBERADO -> 0;
            case EXCECAO -> 1;
            case AGUARDANDO -> 2;
            case BLOQUEADO -> 3;
        };
    }

    private static boolean permiteRetirada(SituacaoLiberacao situacao) {
        return situacao == SituacaoLiberacao.LIBERADO
                || situacao == SituacaoLiberacao.EXCECAO;
    }

    private static String orientacao(SituacaoLiberacao situacao) {
        return switch (situacao) {
            case LIBERADO -> "Pode liberar a chave.";
            case EXCECAO -> "Pode liberar a chave por exceção do supervisor.";
            case AGUARDANDO -> "Não liberar a chave. Orientar a pessoa a procurar o supervisor.";
            case BLOQUEADO -> "Não liberar a chave. Orientar a pessoa a procurar o Registro.";
        };
    }
}
