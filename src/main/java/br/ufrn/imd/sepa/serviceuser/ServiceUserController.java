package br.ufrn.imd.sepa.serviceuser;

import br.ufrn.imd.sepa.entity.Modalidade;
import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.repository.UsuarioAtendidoRepository;
import br.ufrn.imd.sepa.sessao.PerfisPermitidos;
import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/service-users")
public class ServiceUserController {

    public record ServiceUserOption(UUID id, String name, List<ModalidadeTipo> modalities) {
    }

    private final UsuarioAtendidoRepository serviceUsers;

    public ServiceUserController(UsuarioAtendidoRepository serviceUsers) {
        this.serviceUsers = serviceUsers;
    }

    @GetMapping
    @PerfisPermitidos(Perfil.ATUANTE)
    @Transactional(readOnly = true)
    public List<ServiceUserOption> list() {
        return serviceUsers.findAllByOrderByPessoaNomeAsc().stream()
                .map(user -> new ServiceUserOption(user.getId(), user.getPessoa().getNome(),
                        user.getModalidades().stream().map(Modalidade::getTipo).sorted().toList()))
                .toList();
    }
}
