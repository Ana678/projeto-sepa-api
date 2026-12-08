package br.ufrn.imd.sepa.report;

import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.report.dto.InteractionsReport;
import br.ufrn.imd.sepa.report.dto.ManagementReport;
import br.ufrn.imd.sepa.report.dto.SupervisionsReport;
import br.ufrn.imd.sepa.sessao.PerfisPermitidos;
import java.time.LocalDate;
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
}
