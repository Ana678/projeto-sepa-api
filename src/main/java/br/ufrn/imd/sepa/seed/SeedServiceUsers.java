package br.ufrn.imd.sepa.seed;

import br.ufrn.imd.sepa.entity.Modalidade;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.UsuarioAtendido;
import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import br.ufrn.imd.sepa.enums.VinculoUFRN;
import br.ufrn.imd.sepa.repository.ModalidadeRepository;
import br.ufrn.imd.sepa.repository.PessoaRepository;
import br.ufrn.imd.sepa.repository.UsuarioAtendidoRepository;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "sepa.seed.enabled", havingValue = "true", matchIfMissing = true)
public class SeedServiceUsers implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedServiceUsers.class);

    private final ModalidadeRepository modalities;
    private final PessoaRepository people;
    private final UsuarioAtendidoRepository serviceUsers;

    public SeedServiceUsers(ModalidadeRepository modalities, PessoaRepository people, UsuarioAtendidoRepository serviceUsers) {
        this.modalities = modalities;
        this.people = people;
        this.serviceUsers = serviceUsers;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (ModalidadeTipo type : ModalidadeTipo.values()) {
            if (modalities.findByTipo(type).isEmpty()) {
                Modalidade modality = new Modalidade();
                modality.setTipo(type);
                modalities.save(modality);
            }
        }

        if (serviceUsers.count() > 0) {
            return;
        }
        serviceUser("Marcos A. Ferreira", VinculoUFRN.ALUNO, "Engenharia Civil", LocalDate.of(2026, 3, 10), ModalidadeTipo.PSICOTERAPIA);
        serviceUser("Luana P. Costa", VinculoUFRN.EXTERNO, null, LocalDate.of(2025, 9, 2), ModalidadeTipo.PSICOTERAPIA,
                ModalidadeTipo.NEUROPSICOLOGIA);
        serviceUser("Rafael T. Nunes", VinculoUFRN.ALUNO, "Direito", LocalDate.of(2026, 5, 20), ModalidadeTipo.PLANTAO_PSICOLOGICO);
        serviceUser("Carla M. Rocha", VinculoUFRN.SERVIDOR, null, LocalDate.of(2026, 2, 14), ModalidadeTipo.ATENCAO_PSICOLOGICA);
        serviceUser("Pedro H. Alves", VinculoUFRN.EXTERNO, null, LocalDate.of(2026, 8, 3), ModalidadeTipo.PSICOPEDAGOGIA);
        serviceUser("Joana S. Melo", VinculoUFRN.ALUNO, "Psicologia", LocalDate.of(2026, 4, 1), ModalidadeTipo.GRUPO,
                ModalidadeTipo.PSICOTERAPIA);
        log.info("Seed: {} usuários atendidos fictícios", serviceUsers.count());
    }

    private void serviceUser(String name, VinculoUFRN ufrnLink, String course, LocalDate firstSession, ModalidadeTipo... types) {
        Pessoa person = new Pessoa();
        person.setNome(name);
        people.save(person);

        Set<Modalidade> userModalities = Arrays.stream(types)
                .map(type -> modalities.findByTipo(type).orElseThrow())
                .collect(Collectors.toCollection(HashSet::new));

        UsuarioAtendido user = new UsuarioAtendido();
        user.setPessoa(person);
        user.setVinculoUFRN(ufrnLink);
        user.setCurso(course);
        user.setPrimeiroAtendimento(firstSession);
        user.setModalidades(userModalities);
        serviceUsers.save(user);
    }
}
