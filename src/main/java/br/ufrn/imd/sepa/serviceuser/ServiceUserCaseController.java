package br.ufrn.imd.sepa.serviceuser;

import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.serviceuser.dto.ServiceUserCase;
import br.ufrn.imd.sepa.sessao.PerfisPermitidos;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Usuários e casos do Setor de Registro (UC07): tempo de atendimento e alertas do limite de 1 ano. */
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
}
