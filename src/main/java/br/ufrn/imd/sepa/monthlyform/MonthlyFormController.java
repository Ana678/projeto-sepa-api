package br.ufrn.imd.sepa.monthlyform;

import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.monthlyform.dto.MonthlyFormResponse;
import br.ufrn.imd.sepa.monthlyform.dto.MyMonthlyFormsResponse;
import br.ufrn.imd.sepa.monthlyform.dto.SaveMonthlyFormRequest;
import br.ufrn.imd.sepa.sessao.PerfisPermitidos;
import br.ufrn.imd.sepa.sessao.PessoaAtual;
import jakarta.validation.Valid;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/monthly-forms")
@PerfisPermitidos(Perfil.ATUANTE)
public class MonthlyFormController {

    private final MonthlyFormService service;

    public MonthlyFormController(MonthlyFormService service) {
        this.service = service;
    }

    @GetMapping("/me")
    public MyMonthlyFormsResponse me(@PessoaAtual Pessoa person) {
        return service.me(person);
    }

    /** Se a ficha nunca foi salva, devolve um rascunho vazio (id null) sem criar nada. */
    @GetMapping("/{linkId}/{reference}")
    public MonthlyFormResponse get(@PessoaAtual Pessoa person, @PathVariable UUID linkId, @PathVariable String reference) {
        return service.get(person, linkId, parse(reference));
    }

    @PutMapping("/{linkId}/{reference}")
    public MonthlyFormResponse save(@PessoaAtual Pessoa person, @PathVariable UUID linkId, @PathVariable String reference,
            @Valid @RequestBody SaveMonthlyFormRequest request) {
        return service.save(person, linkId, parse(reference), request);
    }

    @PostMapping("/{id}/submit")
    public MonthlyFormResponse submit(@PessoaAtual Pessoa person, @PathVariable UUID id) {
        return service.submit(person, id);
    }

    private static YearMonth parse(String reference) {
        try {
            return ReferenceMonth.parse(reference);
        } catch (DateTimeParseException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mês inválido. Use o formato AAAA-MM.");
        }
    }
}
