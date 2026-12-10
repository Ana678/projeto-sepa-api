package br.ufrn.imd.sepa.nadaconsta;

import br.ufrn.imd.sepa.entity.FichaMensal;
import br.ufrn.imd.sepa.entity.HistoricoNadaConsta;
import br.ufrn.imd.sepa.entity.HistoricoVinculoNadaConsta;
import br.ufrn.imd.sepa.entity.PendenciaNadaConsta;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.Vinculo;
import br.ufrn.imd.sepa.enums.OrigemPendencia;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.enums.StatusFicha;
import br.ufrn.imd.sepa.enums.StatusPendencia;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import br.ufrn.imd.sepa.monthlyform.ReferenceMonth;
import br.ufrn.imd.sepa.nadaconsta.dto.DiscenteResumo;
import br.ufrn.imd.sepa.nadaconsta.dto.NadaConstaResponse;
import br.ufrn.imd.sepa.repository.FichaMensalRepository;
import br.ufrn.imd.sepa.repository.HistoricoNadaConstaRepository;
import br.ufrn.imd.sepa.repository.PendenciaNadaConstaRepository;
import br.ufrn.imd.sepa.repository.PessoaRepository;
import br.ufrn.imd.sepa.repository.VinculoRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Nada Consta (UC09): o histórico do discente por ano, o que ainda está pendente e a emissão do documento.
 *
 * <p>Pendência de ficha vem de duas fontes. Dos meses em que a ficha já é feita no sistema (a partir de
 * {@code sepa.nada-consta.fichas-desde}), ela é calculada: cada mês de vínculo até o mês de referência atual precisa
 * de ficha validada. Dos anos anteriores (planilhas) e do SigSaúde, ela vem registrada em {@link PendenciaNadaConsta}
 * e sai quando o Registro marca como resolvida.
 */
@Service
public class NadaConstaService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter LONG_DATE = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale.of("pt", "BR"));

    private final PessoaRepository people;
    private final VinculoRepository links;
    private final FichaMensalRepository forms;
    private final HistoricoNadaConstaRepository histories;
    private final PendenciaNadaConstaRepository pendencies;
    private final Clock clock;
    private final YearMonth formsSince;

    public NadaConstaService(PessoaRepository people, VinculoRepository links, FichaMensalRepository forms,
            HistoricoNadaConstaRepository histories, PendenciaNadaConstaRepository pendencies, Clock clock,
            @Value("${sepa.nada-consta.fichas-desde:2026-11}") String formsSince) {
        this.people = people;
        this.links = links;
        this.forms = forms;
        this.histories = histories;
        this.pendencies = pendencies;
        this.clock = clock;
        this.formsSince = ReferenceMonth.parse(formsSince);
    }

    @Transactional(readOnly = true)
    public List<DiscenteResumo> list() {
        return people.findByPerfilIsNotNullOrderByPerfilAscNomeAsc().stream()
                .filter(person -> person.getPerfil() == Perfil.ATUANTE)
                .map(this::build)
                .filter(history -> !history.anos().isEmpty())
                .map(history -> new DiscenteResumo(history.pessoaId(), history.nome(),
                        history.anos().stream().map(NadaConstaResponse.Ano::ano).toList(), history.totalPendencias()))
                .sorted(Comparator.comparing(DiscenteResumo::nome, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Transactional(readOnly = true)
    public NadaConstaResponse get(UUID personId) {
        return build(student(personId));
    }

    /** Só com nenhuma pendência em nenhum ano; senão 409 com o que falta. */
    @Transactional(readOnly = true)
    public byte[] issue(UUID personId, Pessoa issuer) {
        Pessoa student = student(personId);
        NadaConstaResponse history = build(student);
        if (!history.podeEmitir()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, history.totalPendencias() == 1
                    ? "Há 1 pendência no histórico: o Nada Consta só é emitido sem nenhuma."
                    : "Há " + history.totalPendencias() + " pendências no histórico: o Nada Consta só é emitido sem nenhuma.");
        }
        return document(history, issuer);
    }

    @Transactional
    public NadaConstaResponse markSipac(UUID personId, int year, boolean inserted) {
        Pessoa student = student(personId);
        if (build(student).anos().stream().noneMatch(item -> item.ano() == year)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, year + " não está no histórico de " + student.getNome() + ".");
        }
        HistoricoNadaConsta history = histories.findByPessoaIdAndAno(personId, year).orElseGet(() -> {
            HistoricoNadaConsta created = new HistoricoNadaConsta();
            created.setPessoa(student);
            created.setAno(year);
            created.setVinculos(new ArrayList<>());
            return created;
        });
        history.setInseridoSipac(inserted);
        histories.saveAndFlush(history);
        return build(student);
    }

    /** Pendência registrada (planilha ou SigSaúde) que o Registro conferiu e deu por resolvida. */
    @Transactional
    public NadaConstaResponse resolve(UUID personId, UUID pendencyId) {
        Pessoa student = student(personId);
        PendenciaNadaConsta pendency = pendencies.findById(pendencyId)
                .filter(item -> item.getHistoricoVinculo().getHistorico().getPessoa().getId().equals(personId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pendência não encontrada."));
        if (pendency.getStatus() == StatusPendencia.RESOLVIDA) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Esta pendência já foi resolvida.");
        }
        pendency.setStatus(StatusPendencia.RESOLVIDA);
        pendency.setResolvidaEm(LocalDate.now(clock));
        pendencies.saveAndFlush(pendency);
        return build(student);
    }

    private Pessoa student(UUID personId) {
        return people.findById(personId)
                .filter(person -> person.getPerfil() == Perfil.ATUANTE)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Discente não encontrado."));
    }

    private NadaConstaResponse build(Pessoa student) {
        LocalDate today = LocalDate.now(clock);
        YearMonth current = ReferenceMonth.current(today);
        List<Vinculo> studentLinks = links.findByPessoaIdOrderByDataInicioAsc(student.getId()).stream()
                .filter(link -> !link.getDataInicio().isAfter(today))
                .toList();
        List<HistoricoNadaConsta> stored = histories.findByPessoaIdOrderByAnoAsc(student.getId());
        Map<Integer, HistoricoNadaConsta> storedByYear = stored.stream()
                .collect(Collectors.toMap(HistoricoNadaConsta::getAno, Function.identity()));
        Map<String, FichaMensal> formByLinkAndMonth = forms.findByVinculoPessoaIdOrderByReferenciaDesc(student.getId()).stream()
                .collect(Collectors.toMap(form -> key(form.getVinculo().getId(), YearMonth.from(form.getReferencia())),
                        Function.identity()));

        TreeSet<Integer> years = new TreeSet<>(storedByYear.keySet());
        for (Vinculo link : studentLinks) {
            int last = link.getDataFim() == null || link.getDataFim().isAfter(today) ? today.getYear() : link.getDataFim().getYear();
            for (int year = link.getDataInicio().getYear(); year <= last; year++) {
                years.add(year);
            }
        }

        List<NadaConstaResponse.Ano> result = new ArrayList<>();
        for (int year : years) {
            List<Vinculo> yearLinks = studentLinks.stream().filter(link -> activeIn(link, year)).toList();
            List<NadaConstaResponse.Pendencia> pending = new ArrayList<>();
            for (Vinculo link : yearLinks) {
                pending.addAll(formPendencies(link, year, current, formByLinkAndMonth));
            }
            HistoricoNadaConsta history = storedByYear.get(year);
            if (history != null) {
                for (HistoricoVinculoNadaConsta historyLink : history.getVinculos()) {
                    historyLink.getPendencias().stream()
                            .filter(item -> item.getStatus() == StatusPendencia.ABERTA)
                            .sorted(Comparator.comparing(PendenciaNadaConsta::getReferenciaFicha,
                                    Comparator.nullsLast(Comparator.naturalOrder())))
                            .map(item -> new NadaConstaResponse.Pendencia(item.getId(), item.getOrigem(), item.getDescricao(),
                                    item.getReferenciaFicha() == null ? null
                                            : ReferenceMonth.format(YearMonth.from(item.getReferenciaFicha())),
                                    null, historyLink.getVinculo().getId()))
                            .forEach(pending::add);
                }
            }
            // vínculo de ano anterior ao sistema só aparece pelo histórico registrado
            List<Vinculo> shownLinks = new ArrayList<>(yearLinks);
            if (history != null) {
                history.getVinculos().stream().map(HistoricoVinculoNadaConsta::getVinculo)
                        .filter(link -> shownLinks.stream().noneMatch(shown -> shown.getId().equals(link.getId())))
                        .forEach(shownLinks::add);
            }
            result.add(new NadaConstaResponse.Ano(year, history != null && Boolean.TRUE.equals(history.getInseridoSipac()),
                    shownLinks.stream().map(NadaConstaService::toLink).toList(), pending));
        }

        int total = result.stream().mapToInt(item -> item.pendencias().size()).sum();
        return new NadaConstaResponse(student.getId(), student.getNome(), total == 0 && !result.isEmpty(), total,
                result.reversed());
    }

    /** Cada mês do vínculo naquele ano, de quando a ficha passou a ser feita no sistema até o mês de referência atual. */
    private List<NadaConstaResponse.Pendencia> formPendencies(Vinculo link, int year, YearMonth current,
            Map<String, FichaMensal> formByLinkAndMonth) {
        YearMonth first = max(max(YearMonth.from(link.getDataInicio()), formsSince), YearMonth.of(year, 1));
        YearMonth last = min(YearMonth.of(year, 12), current);
        if (link.getDataFim() != null) {
            last = min(last, YearMonth.from(link.getDataFim()));
        }
        List<NadaConstaResponse.Pendencia> result = new ArrayList<>();
        for (YearMonth month = first; !month.isAfter(last); month = month.plusMonths(1)) {
            FichaMensal form = formByLinkAndMonth.get(key(link.getId(), month));
            StatusFicha status = form == null ? null : form.getStatus();
            if (status != StatusFicha.VALIDADA) {
                result.add(new NadaConstaResponse.Pendencia(null, OrigemPendencia.FICHA,
                        "Ficha de " + ReferenceMonth.label(month) + " " + situation(status), ReferenceMonth.format(month),
                        status, link.getId()));
            }
        }
        return result;
    }

    private static String situation(StatusFicha status) {
        if (status == null) {
            return "não enviada";
        }
        return switch (status) {
            case RASCUNHO -> "em rascunho, não enviada";
            case DEVOLVIDA -> "devolvida para correção";
            case AGUARDANDO_SUPERVISOR -> "aguardando a validação do supervisor";
            case ATRASADA -> "atrasada";
            case VALIDADA -> "validada";
        };
    }

    private byte[] document(NadaConstaResponse history, Pessoa issuer) {
        LocalDateTime now = LocalDateTime.now(clock);
        SimplePdf pdf = new SimplePdf()
                .text("UNIVERSIDADE FEDERAL DO RIO GRANDE DO NORTE", 11, true, SimplePdf.Align.CENTER)
                .text("SEPA - Serviço de Psicologia Aplicada", 11, false, SimplePdf.Align.CENTER)
                .space(36)
                .text("NADA CONSTA", 18, true, SimplePdf.Align.CENTER)
                .space(24)
                .text("Declaramos, para os devidos fins, que " + history.nome() + " atuou no Serviço de Psicologia Aplicada "
                        + "(SEPA) nos períodos abaixo e não possui pendências junto ao serviço: as fichas de acompanhamento "
                        + "mensal foram entregues e validadas, e não há prontuários em aberto.", 11, false, SimplePdf.Align.LEFT)
                .space(12);
        for (NadaConstaResponse.Ano year : history.anos().reversed()) {
            for (NadaConstaResponse.Vinculo link : year.vinculos()) {
                pdf.text(year.ano() + ": " + describe(link), 11, false, SimplePdf.Align.LEFT);
            }
        }
        return pdf.space(24)
                .text("Natal, " + LONG_DATE.format(now.toLocalDate()) + ".", 11, false, SimplePdf.Align.LEFT)
                .space(48)
                .text("Emitido por " + issuer.getNome() + " (Setor de Registro) no sistema do SEPA em "
                        + DATE.format(now.toLocalDate()) + " às " + now.toLocalTime().withSecond(0).withNano(0) + ".", 9, false,
                        SimplePdf.Align.LEFT)
                .toBytes();
    }

    /** "Estágio - 4º ano, supervisão de Profa. Helena Duarte, de 02/03/2026 a 19/12/2026". */
    private static String describe(NadaConstaResponse.Vinculo link) {
        StringBuilder text = new StringBuilder(typeLabel(link.tipo()));
        if (link.projeto() != null) {
            text.append(" - ").append(link.projeto());
        }
        if (link.supervisor() != null) {
            text.append(", supervisão de ").append(link.supervisor());
        }
        text.append(", de ").append(DATE.format(link.dataInicio()));
        text.append(link.dataFim() == null ? " em diante" : " a " + DATE.format(link.dataFim()));
        return text.toString();
    }

    static String typeLabel(TipoVinculo type) {
        return switch (type) {
            case QUARTO_ANO -> "Estágio - 4º ano";
            case QUINTO_ANO -> "Estágio - 5º ano";
            case EXTENSAO -> "Extensão";
            case POS_GRADUACAO -> "Pós-graduação";
            case TECNICO -> "Técnico";
        };
    }

    private static NadaConstaResponse.Vinculo toLink(Vinculo link) {
        return new NadaConstaResponse.Vinculo(link.getId(), link.getTipo(), link.getProjeto(),
                link.getSupervisor() == null ? null : link.getSupervisor().getNome(), link.getDataInicio(), link.getDataFim());
    }

    private static boolean activeIn(Vinculo link, int year) {
        return !link.getDataInicio().isAfter(LocalDate.of(year, 12, 31))
                && (link.getDataFim() == null || !link.getDataFim().isBefore(LocalDate.of(year, 1, 1)));
    }

    private static String key(UUID linkId, YearMonth month) {
        return linkId + "|" + month;
    }

    private static YearMonth max(YearMonth a, YearMonth b) {
        return a.isAfter(b) ? a : b;
    }

    private static YearMonth min(YearMonth a, YearMonth b) {
        return a.isBefore(b) ? a : b;
    }
}
