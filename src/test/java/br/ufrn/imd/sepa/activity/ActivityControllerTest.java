package br.ufrn.imd.sepa.activity;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.ufrn.imd.sepa.config.ClockConfig;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.Projeto;
import br.ufrn.imd.sepa.entity.Vinculo;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import br.ufrn.imd.sepa.repository.PessoaRepository;
import br.ufrn.imd.sepa.repository.ProjetoRepository;
import br.ufrn.imd.sepa.repository.VinculoRepository;
import br.ufrn.imd.sepa.sessao.SessaoInterceptor;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Roda numa transação desfeita no fim: nada fica no banco de dev. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ActivityControllerTest {

    /** "Hoje" é 03/12/2031, longe dos dados de dev. */
    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(ZonedDateTime.of(2031, 12, 3, 10, 0, 0, 0, ClockConfig.ZONE).toInstant(), ClockConfig.ZONE);
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    PessoaRepository people;

    @Autowired
    ProjetoRepository projects;

    @Autowired
    VinculoRepository links;

    Pessoa registry;
    Pessoa supervisor;
    Pessoa practitioner;

    @BeforeEach
    void setUp() {
        registry = person("Registro Atividades", Perfil.REGISTRO);
        supervisor = person("Supervisora Atividades", Perfil.SUPERVISOR);
        practitioner = person("Atuante Atividades", Perfil.ATUANTE);
        Vinculo link = new Vinculo();
        link.setPessoa(practitioner);
        link.setTipo(TipoVinculo.QUINTO_ANO);
        link.setSupervisor(supervisor);
        link.setDataInicio(LocalDate.of(2031, 3, 2));
        links.save(link);
    }

    @Test
    void registersActivityOutsideSepaWithProjectAndListsItInThePeriod() throws Exception {
        Projeto project = new Projeto();
        project.setNome("Projeto Teste Atividades");
        project.setProprio(true);
        projects.save(project);

        create("""
                {"date":"2031-11-20","title":"Oficina na escola","category":"OFICINA","projectId":"%s",
                 "atSepa":false,"location":"Escola Estadual Teste","participations":25}
                """.formatted(project.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.project.name").value("Projeto Teste Atividades"))
                .andExpect(jsonPath("$.project.own").value(true))
                .andExpect(jsonPath("$.location").value("Escola Estadual Teste"))
                .andExpect(jsonPath("$.participations").value(25));

        mvc.perform(get("/api/activities?start=2031-11-01&end=2031-11-30").header(SessaoInterceptor.CABECALHO, id(registry)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title").value(contains("Oficina na escola")));
    }

    @Test
    void supervisionRecordsAttendeesAndCountsThemAsParticipations() throws Exception {
        create("""
                {"date":"2031-11-21","title":"Supervisão de casos","category":"SUPERVISAO","atSepa":true,
                 "participations":99,"supervisorId":"%s","attendeeIds":["%s"]}
                """.formatted(supervisor.getId(), practitioner.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.supervisor.name").value("Supervisora Atividades"))
                .andExpect(jsonPath("$.attendees[*].name").value(contains("Atuante Atividades")))
                .andExpect(jsonPath("$.participations").value(1))
                .andExpect(jsonPath("$.location").doesNotExist());

        mvc.perform(get("/api/reports/supervisions?start=2031-11-01&end=2031-11-30").header(SessaoInterceptor.CABECALHO, id(registry)))
                .andExpect(jsonPath("$.rows[?(@.supervisorName == 'Supervisora Atividades')].participations").value(contains(1)));
    }

    @Test
    void rejectsInconsistentActivities() throws Exception {
        // supervisão sem presentes
        create("""
                {"date":"2031-11-21","title":"Supervisão","category":"SUPERVISAO","atSepa":true,"supervisorId":"%s"}
                """.formatted(supervisor.getId()))
                .andExpect(status().isBadRequest());
        // presente que não é atuante
        create("""
                {"date":"2031-11-21","title":"Supervisão","category":"SUPERVISAO","atSepa":true,
                 "supervisorId":"%s","attendeeIds":["%s"]}
                """.formatted(supervisor.getId(), registry.getId()))
                .andExpect(status().isBadRequest());
        // supervisor fora de supervisão
        create("""
                {"date":"2031-11-21","title":"Palestra","category":"PALESTRA","atSepa":true,"participations":10,
                 "supervisorId":"%s"}
                """.formatted(supervisor.getId()))
                .andExpect(status().isBadRequest());
        // fora do SEPA sem local
        create("""
                {"date":"2031-11-21","title":"Evento","category":"EVENTO","atSepa":false,"participations":10}
                """)
                .andExpect(status().isBadRequest());
        // data no futuro
        create("""
                {"date":"2031-12-04","title":"Grupo","category":"GRUPO","atSepa":true,"participations":8}
                """)
                .andExpect(status().isBadRequest());
        // sem participações
        create("""
                {"date":"2031-11-21","title":"Grupo","category":"GRUPO","atSepa":true}
                """)
                .andExpect(status().isBadRequest());
    }

    @Test
    void optionsListSupervisorsWithTheirPractitionersAndOnlyRegistryCanUse() throws Exception {
        mvc.perform(get("/api/activities/options").header(SessaoInterceptor.CABECALHO, id(registry)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.supervisors[?(@.name == 'Supervisora Atividades')].practitioners[*].name")
                        .value(hasItem("Atuante Atividades")));

        mvc.perform(get("/api/activities").header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(status().isForbidden());
    }

    private ResultActions create(String body) throws Exception {
        return mvc.perform(post("/api/activities")
                .header(SessaoInterceptor.CABECALHO, id(registry))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private Pessoa person(String name, Perfil profile) {
        Pessoa p = new Pessoa();
        p.setNome(name);
        p.setPerfil(profile);
        return people.save(p);
    }

    private static String id(Pessoa p) {
        return p.getId().toString();
    }
}
