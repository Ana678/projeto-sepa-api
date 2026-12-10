package br.ufrn.imd.sepa.sessionrecord;

import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.sessao.PerfisPermitidos;
import br.ufrn.imd.sepa.sessao.PessoaAtual;
import br.ufrn.imd.sepa.sessionrecord.dto.CreateSessionRecordRequest;
import br.ufrn.imd.sepa.sessionrecord.dto.MySessionRecordsResponse;
import br.ufrn.imd.sepa.sessionrecord.dto.SessionRecordResponse;
import br.ufrn.imd.sepa.sessionrecord.dto.SubmitDraftsRequest;
import br.ufrn.imd.sepa.sessionrecord.dto.UpdateSessionRecordRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Prontuário por sessão, lado de quem atendeu: escreve, salva rascunho, envia e corrige o que voltou. */
@RestController
@RequestMapping("/api/session-records")
@PerfisPermitidos(Perfil.ATUANTE)
public class SessionRecordController {

    private final SessionRecordService service;

    public SessionRecordController(SessionRecordService service) {
        this.service = service;
    }

    @GetMapping("/me")
    public MySessionRecordsResponse mine(@PessoaAtual Pessoa practitioner) {
        return service.mine(practitioner);
    }

    @GetMapping("/{id}")
    public SessionRecordResponse get(@PessoaAtual Pessoa practitioner, @PathVariable UUID id) {
        return service.getOwn(practitioner, id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SessionRecordResponse create(@PessoaAtual Pessoa practitioner, @Valid @RequestBody CreateSessionRecordRequest request) {
        return service.create(practitioner, request);
    }

    /** Envia vários rascunhos ao supervisor de uma vez: ou vão todos, ou nenhum. */
    @PostMapping("/submit-drafts")
    public List<SessionRecordResponse> submitDrafts(@PessoaAtual Pessoa practitioner,
            @Valid @RequestBody SubmitDraftsRequest request) {
        return service.submitDrafts(practitioner, request.ids());
    }

    @PutMapping("/{id}")
    public SessionRecordResponse update(@PessoaAtual Pessoa practitioner, @PathVariable UUID id,
            @Valid @RequestBody UpdateSessionRecordRequest request) {
        return service.update(practitioner, id, request);
    }
}
