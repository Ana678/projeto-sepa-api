package br.ufrn.imd.sepa.sessionrecord;

import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.sessao.PerfisPermitidos;
import br.ufrn.imd.sepa.sessao.PessoaAtual;
import br.ufrn.imd.sepa.sessionrecord.dto.ReturnSessionRecordRequest;
import br.ufrn.imd.sepa.sessionrecord.dto.SessionRecordResponse;
import br.ufrn.imd.sepa.sessionrecord.dto.ValidateSessionRecordRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Prontuário por sessão, lado do supervisor: só os dos vínculos que ele supervisiona, e nunca os rascunhos. */
@RestController
@RequestMapping("/api/review/session-records")
@PerfisPermitidos(Perfil.SUPERVISOR)
public class SessionRecordReviewController {

    private final SessionRecordService service;

    public SessionRecordReviewController(SessionRecordService service) {
        this.service = service;
    }

    @GetMapping
    public List<SessionRecordResponse> list(@PessoaAtual Pessoa supervisor) {
        return service.supervised(supervisor);
    }

    @GetMapping("/{id}")
    public SessionRecordResponse get(@PessoaAtual Pessoa supervisor, @PathVariable UUID id) {
        return service.getSupervised(supervisor, id);
    }

    @PostMapping("/{id}/validate")
    public SessionRecordResponse validate(@PessoaAtual Pessoa supervisor, @PathVariable UUID id,
            @Valid @RequestBody(required = false) ValidateSessionRecordRequest request) {
        return service.validate(supervisor, id, request);
    }

    @PostMapping("/{id}/return")
    public SessionRecordResponse returnForCorrection(@PessoaAtual Pessoa supervisor, @PathVariable UUID id,
            @Valid @RequestBody ReturnSessionRecordRequest request) {
        return service.returnForCorrection(supervisor, id, request);
    }
}
