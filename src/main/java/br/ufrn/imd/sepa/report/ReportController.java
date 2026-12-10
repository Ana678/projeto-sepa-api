package br.ufrn.imd.sepa.report;

import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.report.dto.InteractionsReport;
import br.ufrn.imd.sepa.report.dto.ManagementReport;
import br.ufrn.imd.sepa.report.dto.SupervisionsReport;
import br.ufrn.imd.sepa.sessao.PerfisPermitidos;
import java.time.LocalDate;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Relatórios da Gestão e do Setor de Registro (UC10), por período livre e, nos atendimentos, por modalidade. */
@RestController
@RequestMapping("/api/reports")
@PerfisPermitidos({Perfil.GESTAO, Perfil.REGISTRO})
public class ReportController {

    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    @GetMapping("/management")
    public ManagementReport management(@RequestParam(required = false) LocalDate start,
            @RequestParam(required = false) LocalDate end, @RequestParam(required = false) ModalidadeTipo modality) {
        return service.management(start, end, modality);
    }

    @GetMapping("/interactions")
    public InteractionsReport interactions(@RequestParam(required = false) LocalDate start,
            @RequestParam(required = false) LocalDate end, @RequestParam(required = false) ModalidadeTipo modality) {
        return service.interactions(start, end, modality);
    }

    @GetMapping("/supervisions")
    public SupervisionsReport supervisions(@RequestParam(required = false) LocalDate start,
            @RequestParam(required = false) LocalDate end) {
        return service.supervisions(start, end);
    }

    @GetMapping("/{type}/exportar")
    public ResponseEntity<byte[]> export(@org.springframework.web.bind.annotation.PathVariable String type,
            @RequestParam(required = false) LocalDate start, @RequestParam(required = false) LocalDate end,
            @RequestParam(required = false) ModalidadeTipo modality) {
        byte[] pdf = service.export(type, start, end, modality);
        String filename = "relatorio-" + type.toLowerCase(java.util.Locale.ROOT) + ".pdf";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .body(pdf);
    }
}
