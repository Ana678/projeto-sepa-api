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
        return pessoas.findByPerfilIsNotNullOrderByPerfilAscNomeAsc().stream()
                .filter(p -> !vinculos.findByPessoaIdOrderByDataInicioAsc(p.getId()).isEmpty())
                .map(p -> new StudentSummary(p.getId(), p.getNome(), years(p.getId()), openCount(p.getId())))
                .toList();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public StudentHistory history(@PathVariable UUID id) {
        Pessoa pessoa = pessoas.findById(id).orElseThrow();
        List<YearData> years = new ArrayList<>();
        historicos.findByPessoaIdOrderByAnoDesc(id).forEach(h -> {
            // Inicializa as relações lazy enquanto a sessão JPA ainda está aberta.
            h.getVinculos().forEach(v -> {
                v.getVinculo().getTipo();
                v.getPendencias().forEach(p -> p.getStatus());
            });
            years.add(year(h));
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
        HistoricoNadaConsta h = historicos.findByPessoaIdOrderByAnoDesc(id).stream().filter(x -> x.getAno().equals(request.ano())).findFirst().orElseGet(() -> {
            HistoricoNadaConsta x = new HistoricoNadaConsta(); x.setPessoa(pessoas.findById(id).orElseThrow()); x.setAno(request.ano()); x.setVinculos(new ArrayList<>()); return x;
        });
        h.setInseridoSipac(request.inserido()); historicos.save(h); return history(id);
    }

    @PostMapping("/{id}/pendencias/{pendencyId}/resolver")
    @Transactional
    public StudentHistory resolve(@PathVariable UUID id, @PathVariable UUID pendencyId) {
        PendenciaNadaConsta p = pendencias.findById(pendencyId).orElseThrow(); p.setStatus(StatusPendencia.RESOLVIDA); p.setResolvidaEm(LocalDate.now()); pendencias.save(p); return history(id);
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

    private YearData year(HistoricoNadaConsta h) { return new YearData(h.getAno(), Boolean.TRUE.equals(h.getInseridoSipac()), h.getVinculos().stream().map(v -> link(v.getVinculo(), h.getAno())).toList(), h.getVinculos().stream().flatMap(v -> v.getPendencias().stream()).filter(p -> p.getStatus() == StatusPendencia.ABERTA).map(this::pendency).toList()); }
    private LinkData link(Vinculo v, int year) { return new LinkData(v.getId(), v.getTipo().name(), v.getProjeto(), v.getSupervisor() == null ? null : v.getSupervisor().getNome(), v.getDataInicio(), v.getDataFim()); }
    private PendencyData pendency(PendenciaNadaConsta p) { FichaMensal f = p.getReferenciaFicha() == null ? null : fichas.findByVinculoIdAndReferencia(p.getHistoricoVinculo().getVinculo().getId(), p.getReferenciaFicha().withDayOfMonth(1)).orElse(null); return new PendencyData(p.getId(), p.getOrigem().name(), p.getDescricao(), p.getReferenciaFicha() == null ? null : p.getReferenciaFicha().toString(), f == null ? null : f.getStatus().name(), p.getHistoricoVinculo().getVinculo().getId()); }
    private List<Integer> years(UUID id) { Set<Integer> result = new TreeSet<>(Comparator.reverseOrder()); historicos.findByPessoaIdOrderByAnoDesc(id).forEach(h -> result.add(h.getAno())); if (result.isEmpty()) result.add(LocalDate.now().getYear()); return new ArrayList<>(result); }
    private long openCount(UUID id) { return pendencias.countByHistoricoVinculoHistoricoPessoaIdAndStatus(id, StatusPendencia.ABERTA); }

    public record StudentSummary(UUID pessoaId, String nome, List<Integer> anos, long totalPendencias) {}
    public record StudentHistory(UUID pessoaId, String nome, boolean podeEmitir, long totalPendencias, List<YearData> anos) {}
    public record YearData(int ano, boolean inseridoSipac, List<LinkData> vinculos, List<PendencyData> pendencias) {}
    public record LinkData(UUID vinculoId, String tipo, String projeto, String supervisor, LocalDate dataInicio, LocalDate dataFim) {}
    public record PendencyData(UUID id, String origem, String descricao, String referencia, String situacaoFicha, UUID vinculoId) {}
    public record SipacRequest(int ano, boolean inserido) {}
}
