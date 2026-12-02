package br.ufrn.imd.sepa.review;

import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.review.dto.ReturnFormRequest;
import br.ufrn.imd.sepa.review.dto.ReviewFormResponse;
import br.ufrn.imd.sepa.review.dto.ReviewQueueResponse;
import br.ufrn.imd.sepa.sessao.PerfisPermitidos;
import br.ufrn.imd.sepa.sessao.PessoaAtual;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Validação das fichas pelo supervisor de campo (UC02). Cada supervisor só vê as fichas dos vínculos que supervisiona. */
@RestController
@RequestMapping("/api/review")
@PerfisPermitidos(Perfil.SUPERVISOR)
public class ReviewController {

    private final ReviewService service;

    public ReviewController(ReviewService service) {
        this.service = service;
    }

    @GetMapping("/queue")
    public ReviewQueueResponse queue(@PessoaAtual Pessoa supervisor) {
        return service.queue(supervisor);
    }

    @GetMapping("/forms/{id}")
    public ReviewFormResponse get(@PessoaAtual Pessoa supervisor, @PathVariable UUID id) {
        return service.get(supervisor, id);
    }

    @PostMapping("/forms/{id}/validate")
    public ReviewFormResponse validate(@PessoaAtual Pessoa supervisor, @PathVariable UUID id) {
        return service.validate(supervisor, id);
    }

    @PostMapping("/forms/{id}/return")
    public ReviewFormResponse returnForCorrection(@PessoaAtual Pessoa supervisor, @PathVariable UUID id,
            @Valid @RequestBody ReturnFormRequest request) {
        return service.returnForCorrection(supervisor, id, request);
    }
}
