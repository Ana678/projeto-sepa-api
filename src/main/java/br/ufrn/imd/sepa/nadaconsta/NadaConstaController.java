package br.ufrn.imd.sepa.nadaconsta;

import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.nadaconsta.dto.DiscenteResumo;
import br.ufrn.imd.sepa.nadaconsta.dto.NadaConstaResponse;
import br.ufrn.imd.sepa.nadaconsta.dto.SipacRequest;
import br.ufrn.imd.sepa.sessao.PerfisPermitidos;
import br.ufrn.imd.sepa.sessao.PessoaAtual;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Nada Consta (UC09), só para o Setor de Registro. O discente é a pessoa (perfil atuante). */
@RestController
@RequestMapping("/api/nada-consta")
@PerfisPermitidos(Perfil.REGISTRO)
public class NadaConstaController {

    private final NadaConstaService service;

    public NadaConstaController(NadaConstaService service) {
        this.service = service;
    }

    @GetMapping
    public List<DiscenteResumo> list(@PessoaAtual Pessoa registry) {
        return service.list();
    }

    @GetMapping("/{discente}")
    public NadaConstaResponse get(@PessoaAtual Pessoa registry, @PathVariable UUID discente) {
        return service.get(discente);
    }

    /** O PDF do Nada Consta; 409 enquanto houver pendência em qualquer ano. */
    @PostMapping("/{discente}/emitir")
    public ResponseEntity<byte[]> issue(@PessoaAtual Pessoa registry, @PathVariable UUID discente) {
        byte[] pdf = service.issue(discente, registry);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("nada-consta.pdf").build().toString())
                .body(pdf);
    }

    @PatchMapping("/{discente}/sipac")
    public NadaConstaResponse markSipac(@PessoaAtual Pessoa registry, @PathVariable UUID discente,
            @Valid @RequestBody SipacRequest request) {
        return service.markSipac(discente, request.ano(), request.inserido());
    }

    @PostMapping("/{discente}/pendencias/{pendencia}/resolver")
    public NadaConstaResponse resolve(@PessoaAtual Pessoa registry, @PathVariable UUID discente, @PathVariable UUID pendencia) {
        return service.resolve(discente, pendencia);
    }
}
