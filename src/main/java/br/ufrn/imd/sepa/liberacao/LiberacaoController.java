package br.ufrn.imd.sepa.liberacao;

import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.liberacao.dto.LiberacaoResponse;
import br.ufrn.imd.sepa.liberacao.dto.RegistrarRetiradaRequest;
import br.ufrn.imd.sepa.liberacao.dto.RetiradaChaveResponse;
import br.ufrn.imd.sepa.sessao.PerfisPermitidos;
import br.ufrn.imd.sepa.sessao.PessoaAtual;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/liberacao")
@PerfisPermitidos({
        Perfil.RECEPCAO,
        Perfil.REGISTRO,
        Perfil.GESTAO
})
public class LiberacaoController {

    private final LiberacaoService service;

    public LiberacaoController(LiberacaoService service) {
        this.service = service;
    }

    /**
     * Lista as pessoas com vínculo ativo e suas situações de liberação.
     */
    @GetMapping
    public List<LiberacaoResponse> listar(@PessoaAtual Pessoa pessoaAtual) {
        return service.listar().stream()
                .map(liberacao -> visivelPara(pessoaAtual, liberacao))
                .toList();
    }

    /**
     * Consulta a situação de liberação de uma pessoa específica.
     */
    @GetMapping("/{pessoaId}")
    public LiberacaoResponse buscar(@PessoaAtual Pessoa pessoaAtual, @PathVariable UUID pessoaId) {
        return visivelPara(pessoaAtual, service.buscar(pessoaId));
    }

    /**
     * Registra uma retirada de chave.
     * O horário é definido pelo backend, não pelo cliente.
     */
    @PostMapping("/retiradas-chave")
    @PerfisPermitidos({
            Perfil.RECEPCAO,
            Perfil.REGISTRO
    })
    public ResponseEntity<RetiradaChaveResponse> registrarRetirada(
            @PessoaAtual Pessoa pessoaAtual,
            @Valid @RequestBody RegistrarRetiradaRequest request) {

        RetiradaChaveResponse response = service.registrarRetirada(request.pessoaId());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /** A recepção não vê retiradas nem declarações: só nome, vínculo e situação. */
    private static LiberacaoResponse visivelPara(Pessoa pessoaAtual, LiberacaoResponse liberacao) {
        return pessoaAtual.getPerfil() == Perfil.RECEPCAO ? liberacao.paraRecepcao() : liberacao;
    }
}
