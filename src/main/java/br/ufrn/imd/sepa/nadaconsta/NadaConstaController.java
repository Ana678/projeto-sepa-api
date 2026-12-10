package br.ufrn.imd.sepa.nadaconsta;

import br.ufrn.imd.sepa.entity.*;
import br.ufrn.imd.sepa.enums.*;
import br.ufrn.imd.sepa.repository.*;
import br.ufrn.imd.sepa.sessao.PerfisPermitidos;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/nada-consta")
@PerfisPermitidos({Perfil.REGISTRO, Perfil.GESTAO})
public class NadaConstaController {
    private final PessoaRepository pessoas;
    private final VinculoRepository vinculos;
    private final HistoricoNadaConstaRepository historicos;
    private final PendenciaNadaConstaRepository pendencias;
    private final FichaMensalRepository fichas;

    public NadaConstaController(PessoaRepository pessoas, VinculoRepository vinculos,
            HistoricoNadaConstaRepository historicos, PendenciaNadaConstaRepository pendencias,
            FichaMensalRepository fichas) {
        this.pessoas = pessoas; this.vinculos = vinculos; this.historicos = historicos;
        this.pendencias = pendencias; this.fichas = fichas;
    }

    @GetMapping
    public List<StudentSummary> students() {
        List<Pessoa> people = pessoas.findByPerfilIsNotNullOrderByPerfilAscNomeAsc();
        List<UUID> ids = people.stream().map(Pessoa::getId).toList();
        Map<UUID, List<Vinculo>> linksByPerson = vinculos.findByPessoaIdInOrderByDataInicioAsc(ids).stream()
                .collect(Collectors.groupingBy(v -> v.getPessoa().getId()));
        Map<UUID, List<HistoricoNadaConsta>> historiesByPerson = historicos.findByPessoaIdInOrderByAnoDesc(ids).stream()
                .collect(Collectors.groupingBy(h -> h.getPessoa().getId()));
        Map<UUID, Long> openCounts = pendencias.countByPessoaIdsAndStatus(ids, StatusPendencia.ABERTA).stream()
                .collect(Collectors.toMap(PendenciaNadaConstaRepository.OpenCount::getPessoaId,
                        PendenciaNadaConstaRepository.OpenCount::getTotal));
        return people.stream()
                .filter(p -> linksByPerson.containsKey(p.getId()))
                .map(p -> new StudentSummary(p.getId(), p.getNome(), years(historiesByPerson.getOrDefault(p.getId(), List.of())),
                        openCounts.getOrDefault(p.getId(), 0L)))
                .toList();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public StudentHistory history(@PathVariable UUID id) {
        Pessoa pessoa = pessoas.findById(id).orElseThrow(NadaConstaController::notFound);
        List<HistoricoNadaConsta> histories = historicos.findByPessoaIdOrderByAnoDesc(id);
        Map<FichaKey, FichaMensal> forms = forms(histories);
        List<YearData> years = new ArrayList<>();
        histories.forEach(h -> {
            // Inicializa as relações lazy enquanto a sessão JPA ainda está aberta.
            h.getVinculos().forEach(v -> {
                v.getVinculo().getTipo();
                v.getPendencias().forEach(p -> p.getStatus());
            });
            years.add(year(h, forms));
        });
        if (years.isEmpty()) {
            int year = LocalDate.now().getYear();
            years.add(new YearData(year, false, vinculos.findByPessoaIdOrderByDataInicioAsc(id).stream().map(v -> link(v, year)).toList(), List.of()));
        }
        int count = years.stream().mapToInt(y -> y.pendencias().size()).sum();
        return new StudentHistory(id, pessoa.getNome(), count == 0, count, years);
    }

    @PatchMapping("/{id}/sipac")
    @Transactional
    public StudentHistory sipac(@PathVariable UUID id, @RequestBody SipacRequest request) {
        Pessoa pessoa = pessoas.findByIdForUpdate(id).orElseThrow(NadaConstaController::notFound);
        HistoricoNadaConsta h = historicos.findByPessoaIdOrderByAnoDesc(id).stream()
                .filter(x -> x.getAno().equals(request.ano())).findFirst().orElseGet(() -> newHistory(pessoa, request.ano()));
        h.setInseridoSipac(request.inserido()); historicos.save(h); return history(id);
    }

    @PostMapping("/{id}/pendencias/{pendencyId}/resolver")
    @Transactional
    public StudentHistory resolve(@PathVariable UUID id, @PathVariable UUID pendencyId) {
        Pessoa pessoa = pessoas.findById(id).orElseThrow(NadaConstaController::notFound);
        PendenciaNadaConsta p = pendencias.findById(pendencyId)
                .filter(item -> item.getHistoricoVinculo().getHistorico().getPessoa().getId().equals(pessoa.getId()))
                .orElseThrow(NadaConstaController::notFound);
        p.setStatus(StatusPendencia.RESOLVIDA); p.setResolvidaEm(LocalDate.now()); pendencias.save(p); return history(id);
    }

    @PostMapping("/{id}/emitir")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> issue(@PathVariable UUID id) throws Exception {
        StudentHistory h = history(id);
        if (!h.podeEmitir()) return ResponseEntity.badRequest().body(new byte[0]);
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(); doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText(); cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD), 16); cs.newLineAtOffset(72, 720); cs.showText("Nada Consta - SEPA"); cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12); cs.newLineAtOffset(0, -30); cs.showText("Discente: " + h.nome()); cs.newLineAtOffset(0, -24); cs.showText("Nao constam pendencias no sistema."); cs.endText();
            }
            doc.save(out); return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).body(out.toByteArray());
        }
    }

    private YearData year(HistoricoNadaConsta h, Map<FichaKey, FichaMensal> forms) { return new YearData(h.getAno(), Boolean.TRUE.equals(h.getInseridoSipac()), h.getVinculos().stream().map(v -> link(v.getVinculo(), h.getAno())).toList(), h.getVinculos().stream().flatMap(v -> v.getPendencias().stream()).filter(p -> p.getStatus() == StatusPendencia.ABERTA).map(p -> pendency(p, forms)).toList()); }
    private LinkData link(Vinculo v, int year) { return new LinkData(v.getId(), v.getTipo().name(), v.getProjeto(), v.getSupervisor() == null ? null : v.getSupervisor().getNome(), v.getDataInicio(), v.getDataFim()); }
    private PendencyData pendency(PendenciaNadaConsta p, Map<FichaKey, FichaMensal> forms) {
        LocalDate reference = p.getReferenciaFicha() == null ? null : p.getReferenciaFicha().withDayOfMonth(1);
        FichaMensal f = reference == null ? null : forms.get(new FichaKey(p.getHistoricoVinculo().getVinculo().getId(), reference));
        return new PendencyData(p.getId(), p.getOrigem().name(), p.getDescricao(),
                p.getReferenciaFicha() == null ? null : p.getReferenciaFicha().toString(),
                f == null ? null : f.getStatus().name(), p.getHistoricoVinculo().getVinculo().getId());
    }

    private List<Integer> years(List<HistoricoNadaConsta> histories) {
        Set<Integer> result = new TreeSet<>(Comparator.reverseOrder());
        histories.forEach(h -> result.add(h.getAno()));
        if (result.isEmpty()) result.add(LocalDate.now().getYear());
        return new ArrayList<>(result);
    }

    private Map<FichaKey, FichaMensal> forms(List<HistoricoNadaConsta> histories) {
        List<PendenciaNadaConsta> pending = histories.stream().flatMap(h -> h.getVinculos().stream())
                .flatMap(v -> v.getPendencias().stream()).filter(p -> p.getReferenciaFicha() != null).toList();
        if (pending.isEmpty()) return Map.of();
        List<UUID> linkIds = pending.stream().map(p -> p.getHistoricoVinculo().getVinculo().getId()).distinct().toList();
        List<LocalDate> references = pending.stream().map(p -> p.getReferenciaFicha().withDayOfMonth(1)).distinct().toList();
        return fichas.findByVinculoIdInAndReferenciaIn(linkIds, references).stream()
                .collect(Collectors.toMap(f -> new FichaKey(f.getVinculo().getId(), f.getReferencia()), f -> f));
    }

    private HistoricoNadaConsta newHistory(Pessoa pessoa, int year) {
        HistoricoNadaConsta history = new HistoricoNadaConsta();
        history.setPessoa(pessoa);
        history.setAno(year);
        history.setVinculos(new ArrayList<>(vinculos.findByPessoaIdOrderByDataInicioAsc(pessoa.getId()).stream().map(link -> {
            HistoricoVinculoNadaConsta historicalLink = new HistoricoVinculoNadaConsta();
            historicalLink.setHistorico(history);
            historicalLink.setVinculo(link);
            historicalLink.setPendencias(new ArrayList<>());
            return historicalLink;
        }).toList()));
        return history;
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Pessoa não encontrada.");
    }

    private record FichaKey(UUID vinculoId, LocalDate referencia) {}

    public record StudentSummary(UUID pessoaId, String nome, List<Integer> anos, long totalPendencias) {}
    public record StudentHistory(UUID pessoaId, String nome, boolean podeEmitir, long totalPendencias, List<YearData> anos) {}
    public record YearData(int ano, boolean inseridoSipac, List<LinkData> vinculos, List<PendencyData> pendencias) {}
    public record LinkData(UUID vinculoId, String tipo, String projeto, String supervisor, LocalDate dataInicio, LocalDate dataFim) {}
    public record PendencyData(UUID id, String origem, String descricao, String referencia, String situacaoFicha, UUID vinculoId) {}
    public record SipacRequest(int ano, boolean inserido) {}
}
