package br.ufrn.imd.sepa.serviceuser;

import br.ufrn.imd.sepa.entity.Modalidade;
import br.ufrn.imd.sepa.entity.MudancaSituacao;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.ProrrogacaoAtendimento;
import br.ufrn.imd.sepa.entity.UsuarioAtendido;
import br.ufrn.imd.sepa.enums.AlertaLimite;
import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import br.ufrn.imd.sepa.repository.MudancaSituacaoRepository;
import br.ufrn.imd.sepa.repository.ProrrogacaoAtendimentoRepository;
import br.ufrn.imd.sepa.repository.UsuarioAtendidoRepository;
import br.ufrn.imd.sepa.repository.UsuarioAtendidoRepository.ValidatedAttendance;
import br.ufrn.imd.sepa.serviceuser.dto.ExtensionRequest;
import br.ufrn.imd.sepa.serviceuser.dto.ServiceUserCase;
import br.ufrn.imd.sepa.serviceuser.dto.StatusChange;
import br.ufrn.imd.sepa.serviceuser.dto.StatusChangeRequest;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Usuários e casos (UC07): junta o cadastro com o que as fichas validadas dizem. A primeira sessão é a mais antiga
 * entre o cadastro (histórico de antes do sistema) e as fichas validadas; as modalidades são as do cadastro mais as
 * que aparecem nas fichas.
 */
@Service
public class ServiceUserCaseService {

    private final UsuarioAtendidoRepository serviceUsers;
    private final ProrrogacaoAtendimentoRepository extensions;
    private final MudancaSituacaoRepository statusChanges;
    private final Clock clock;

    public ServiceUserCaseService(UsuarioAtendidoRepository serviceUsers, ProrrogacaoAtendimentoRepository extensions,
            MudancaSituacaoRepository statusChanges, Clock clock) {
        this.serviceUsers = serviceUsers;
        this.extensions = extensions;
        this.statusChanges = statusChanges;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ServiceUserCase> list() {
        LocalDate today = LocalDate.now(clock);
        Map<UUID, List<ValidatedAttendance>> attendance = serviceUsers.findValidatedAttendance().stream()
                .collect(Collectors.groupingBy(ValidatedAttendance::getUserId));
        Map<UUID, ProrrogacaoAtendimento> extensionByUser = extensions.findAll().stream()
                .collect(Collectors.toMap(extension -> extension.getUsuario().getId(), Function.identity()));

        return serviceUsers.findAllByOrderByPessoaNomeAsc().stream()
                .map(user -> toCase(user, attendance.getOrDefault(user.getId(), List.of()), extensionByUser.get(user.getId()),
                        today))
                .toList();
    }

    @Transactional
    public ServiceUserCase extend(Pessoa registeredBy, UUID userId, ExtensionRequest request) {
        LocalDate today = LocalDate.now(clock);
        if (request.authorizedOn().isAfter(today)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A data da autorização não pode estar no futuro.");
        }
        ServiceUserCase current = list().stream()
                .filter(item -> item.id().equals(userId))
                .findFirst()
                .orElseThrow(ServiceUserCaseService::notFound);
        if (current.extension() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "O atendimento deste usuário já foi prorrogado.");
        }
        if (current.limit() == AlertaLimite.SEM_ATENDIMENTO || current.limit() == AlertaLimite.ENCERRADO) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Só é possível prorrogar um caso em atendimento.");
        }

        ProrrogacaoAtendimento extension = new ProrrogacaoAtendimento();
        extension.setUsuario(serviceUsers.getReferenceById(userId));
        extension.setAutorizadaPor(request.authorizedBy().strip());
        extension.setAutorizadaEm(request.authorizedOn());
        extension.setMotivo(request.reason().strip());
        extension.setRegistradaPor(registeredBy);
        extensions.save(extension);

        return list().stream().filter(item -> item.id().equals(userId)).findFirst().orElseThrow();
    }

    @Transactional(readOnly = true)
    public List<StatusChange> history(UUID userId) {
        if (!serviceUsers.existsById(userId)) {
            throw notFound();
        }
        return statusChanges.findByUsuarioIdOrderByDataDescRegistradaEmDesc(userId).stream().map(StatusChange::of).toList();
    }

    /**
     * Registra a nova situação do caso (os dois campos) com data e observação. Uma mudança não pode ser anterior à
     * última registrada, para que a situação atual seja sempre a da mudança mais recente.
     */
    @Transactional
    public ServiceUserCase changeStatus(Pessoa registeredBy, UUID userId, StatusChangeRequest request) {
        if (request.date().isAfter(LocalDate.now(clock))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A data da mudança não pode estar no futuro.");
        }
        if (request.outcome() == request.secondOutcome()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A segunda situação precisa ser diferente da primeira.");
        }
        UsuarioAtendido user = serviceUsers.findById(userId).orElseThrow(ServiceUserCaseService::notFound);
        statusChanges.findFirstByUsuarioIdOrderByDataDescRegistradaEmDesc(userId)
                .filter(last -> request.date().isBefore(last.getData()))
                .ifPresent(last -> {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "A data não pode ser anterior à última mudança registrada (" + last.getData() + ").");
                });

        MudancaSituacao change = new MudancaSituacao();
        change.setUsuario(user);
        change.setDesfecho1(request.outcome());
        change.setDesfecho2(request.secondOutcome());
        change.setData(request.date());
        change.setObservacao(request.note().strip());
        change.setRegistradaPor(registeredBy);
        statusChanges.save(change);

        user.setDesfecho1(request.outcome());
        user.setDesfecho2(request.secondOutcome());

        return list().stream().filter(item -> item.id().equals(userId)).findFirst().orElseThrow();
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário atendido não encontrado.");
    }

    private static ServiceUserCase toCase(UsuarioAtendido user, List<ValidatedAttendance> attendance,
            ProrrogacaoAtendimento extension, LocalDate today) {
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
        boolean extended = extension != null;
        boolean closed = ServiceLimit.closed(user.getDesfecho1(), user.getDesfecho2());

        return new ServiceUserCase(user.getId(), user.getPessoa().getNome(), user.getVinculoUFRN(), user.getCurso(),
                modalities, firstSession, firstSession == null ? null : ChronoUnit.MONTHS.between(firstSession, today),
                ServiceLimit.status(firstSession, closed, extended, today), ServiceLimit.limitDate(firstSession, extended),
                user.getDesfecho1(), user.getDesfecho2(), extended ? toExtension(extension) : null);
    }

    private static ServiceUserCase.Extension toExtension(ProrrogacaoAtendimento extension) {
        return new ServiceUserCase.Extension(extension.getAutorizadaPor(), extension.getAutorizadaEm(), extension.getMotivo(),
                extension.getRegistradaPor().getNome(), extension.getRegistradaEm());
    }
}
