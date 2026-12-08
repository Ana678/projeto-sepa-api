package br.ufrn.imd.sepa.serviceuser;

import br.ufrn.imd.sepa.entity.Modalidade;
import br.ufrn.imd.sepa.entity.UsuarioAtendido;
import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import br.ufrn.imd.sepa.repository.UsuarioAtendidoRepository;
import br.ufrn.imd.sepa.repository.UsuarioAtendidoRepository.ValidatedAttendance;
import br.ufrn.imd.sepa.serviceuser.dto.ServiceUserCase;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Usuários e casos (UC07): junta o cadastro com o que as fichas validadas dizem. A primeira sessão é a mais antiga
 * entre o cadastro (histórico de antes do sistema) e as fichas validadas; as modalidades são as do cadastro mais as
 * que aparecem nas fichas.
 */
@Service
public class ServiceUserCaseService {

    private final UsuarioAtendidoRepository serviceUsers;
    private final Clock clock;

    public ServiceUserCaseService(UsuarioAtendidoRepository serviceUsers, Clock clock) {
        this.serviceUsers = serviceUsers;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ServiceUserCase> list() {
        LocalDate today = LocalDate.now(clock);
        Map<UUID, List<ValidatedAttendance>> attendance = serviceUsers.findValidatedAttendance().stream()
                .collect(Collectors.groupingBy(ValidatedAttendance::getUserId));

        return serviceUsers.findAllByOrderByPessoaNomeAsc().stream()
                .map(user -> toCase(user, attendance.getOrDefault(user.getId(), List.of()), today))
                .toList();
    }

    private static ServiceUserCase toCase(UsuarioAtendido user, List<ValidatedAttendance> attendance, LocalDate today) {
        LocalDate firstSession = Stream.concat(Stream.of(user.getPrimeiroAtendimento()),
                        attendance.stream().map(ValidatedAttendance::getFirstSession))
                .filter(Objects::nonNull)
                .min(LocalDate::compareTo)
                .orElse(null);
        List<ModalidadeTipo> modalities = Stream.concat(user.getModalidades().stream().map(Modalidade::getTipo),
                        attendance.stream().map(ValidatedAttendance::getModality))
                .distinct()
                .sorted()
                .toList();
        boolean closed = ServiceLimit.closed(user.getDesfecho1(), user.getDesfecho2());

        return new ServiceUserCase(user.getId(), user.getPessoa().getNome(), user.getVinculoUFRN(), user.getCurso(),
                modalities, firstSession, firstSession == null ? null : ChronoUnit.MONTHS.between(firstSession, today),
                ServiceLimit.status(firstSession, closed, today), ServiceLimit.limitDate(firstSession),
                user.getDesfecho1(), user.getDesfecho2());
    }
}
