package br.ufrn.imd.sepa.serviceuser;

import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.serviceuser.dto.ExtensionRequest;
import br.ufrn.imd.sepa.serviceuser.dto.ServiceUserCase;
import br.ufrn.imd.sepa.serviceuser.dto.StatusChange;
import br.ufrn.imd.sepa.serviceuser.dto.StatusChangeRequest;
import br.ufrn.imd.sepa.sessao.PerfisPermitidos;
import br.ufrn.imd.sepa.sessao.PessoaAtual;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Usuários e casos do Setor de Registro (UC07): tempo de atendimento, alertas do limite de 1 ano, prorrogação e o
 * histórico de situações de cada caso.
 */
@RestController
@RequestMapping("/api/service-users")
@PerfisPermitidos(Perfil.REGISTRO)
public class ServiceUserCaseController {

    private final ServiceUserCaseService service;

    public ServiceUserCaseController(ServiceUserCaseService service) {
        this.service = service;
    }

    @GetMapping("/cases")
    public List<ServiceUserCase> list() {
        return service.list();
    }

    @PostMapping("/{id}/extension")
    public ServiceUserCase extend(@PessoaAtual Pessoa registeredBy, @PathVariable UUID id,
            @Valid @RequestBody ExtensionRequest request) {
        return service.extend(registeredBy, id, request);
    }

    @GetMapping("/{id}/status-changes")
    public List<StatusChange> history(@PathVariable UUID id) {
        return service.history(id);
    }

    @PostMapping("/{id}/status-changes")
    public ServiceUserCase changeStatus(@PessoaAtual Pessoa registeredBy, @PathVariable UUID id,
            @Valid @RequestBody StatusChangeRequest request) {
        return service.changeStatus(registeredBy, id, request);
    }
}
