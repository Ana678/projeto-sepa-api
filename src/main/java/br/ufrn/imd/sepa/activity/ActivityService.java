package br.ufrn.imd.sepa.activity;

import br.ufrn.imd.sepa.activity.dto.Activity;
import br.ufrn.imd.sepa.activity.dto.ActivityOptions;
import br.ufrn.imd.sepa.activity.dto.ActivityRequest;
import br.ufrn.imd.sepa.activity.dto.PersonRef;
import br.ufrn.imd.sepa.activity.dto.ProjectRef;
import br.ufrn.imd.sepa.entity.AtividadeColetiva;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.Vinculo;
import br.ufrn.imd.sepa.enums.CategoriaAtividade;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.repository.AtividadeColetivaRepository;
import br.ufrn.imd.sepa.repository.PessoaRepository;
import br.ufrn.imd.sepa.repository.ProjetoRepository;
import br.ufrn.imd.sepa.repository.VinculoRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ActivityService {

    private final AtividadeColetivaRepository activities;
    private final ProjetoRepository projects;
    private final PessoaRepository people;
    private final VinculoRepository links;
    private final Clock clock;

    public ActivityService(AtividadeColetivaRepository activities, ProjetoRepository projects, PessoaRepository people,
            VinculoRepository links, Clock clock) {
        this.activities = activities;
        this.projects = projects;
        this.people = people;
        this.links = links;
        this.clock = clock;
    }

    /** Sem período, vale o ano corrente até hoje, como nos relatórios. */
    @Transactional(readOnly = true)
    public List<Activity> list(LocalDate start, LocalDate end) {
        LocalDate today = LocalDate.now(clock);
        LocalDate from = start != null ? start : today.withDayOfYear(1);
        LocalDate to = end != null ? end : today;
        if (from.isAfter(to)) {
            throw badRequest("O início do período precisa ser antes do fim.");
        }
        return activities.findByDataBetweenOrderByDataDescTituloAsc(from, to).stream().map(Activity::of).toList();
    }

    @Transactional(readOnly = true)
    public ActivityOptions options() {
        LocalDate today = LocalDate.now(clock);
        List<ActivityOptions.Supervisor> supervisors = people.findByPerfilIsNotNullOrderByPerfilAscNomeAsc().stream()
                .filter(person -> person.getPerfil() == Perfil.SUPERVISOR)
                .map(supervisor -> new ActivityOptions.Supervisor(supervisor.getId(), supervisor.getNome(),
                        links.findBySupervisorIdOrderByPessoaNomeAsc(supervisor.getId()).stream()
                                .filter(link -> link.getDataFim() == null || !link.getDataFim().isBefore(today))
                                .map(Vinculo::getPessoa)
                                .distinct()
                                .map(PersonRef::of)
                                .toList()))
                .toList();
        return new ActivityOptions(projects.findAllByOrderByNomeAsc().stream().map(ProjectRef::of).toList(), supervisors);
    }

    @Transactional
    public Activity create(ActivityRequest request) {
        if (request.date().isAfter(LocalDate.now(clock))) {
            throw badRequest("A data da atividade não pode ser no futuro.");
        }
        if (!request.atSepa() && isBlank(request.location())) {
            throw badRequest("Informe o local da atividade fora do SEPA.");
        }

        AtividadeColetiva activity = new AtividadeColetiva();
        activity.setData(request.date());
        activity.setTitulo(request.title().strip());
        activity.setCategoria(request.category());
        activity.setNoEspacoSEPA(request.atSepa());
        activity.setLocal(request.atSepa() ? null : request.location().strip());
        if (request.projectId() != null) {
            activity.setProjeto(projects.findById(request.projectId())
                    .orElseThrow(() -> badRequest("Projeto não encontrado.")));
        }

        boolean hasAttendees = request.attendeeIds() != null && !request.attendeeIds().isEmpty();
        if (request.category() == CategoriaAtividade.SUPERVISAO) {
            if (request.supervisorId() == null || !hasAttendees) {
                throw badRequest("Supervisão pede o supervisor e os atuantes presentes.");
            }
            activity.setSupervisor(withProfile(List.of(request.supervisorId()), Perfil.SUPERVISOR, "Supervisor não encontrado.")
                    .getFirst());
            activity.setPresentes(new HashSet<>(withProfile(request.attendeeIds(), Perfil.ATUANTE,
                    "Presentes precisam ser atuantes cadastrados.")));
            activity.setParticipacoes(activity.getPresentes().size());
        } else {
            if (request.supervisorId() != null || hasAttendees) {
                throw badRequest("Supervisor e presentes só se registram nas supervisões.");
            }
            if (request.participations() == null) {
                throw badRequest("Informe o número de participações.");
            }
            activity.setParticipacoes(request.participations());
        }
        return Activity.of(activities.save(activity));
    }

    private List<Pessoa> withProfile(Collection<UUID> ids, Perfil profile, String message) {
        List<Pessoa> found = people.findAllById(new HashSet<>(ids));
        if (found.size() != new HashSet<>(ids).size() || found.stream().anyMatch(person -> person.getPerfil() != profile)) {
            throw badRequest(message);
        }
        return found;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
