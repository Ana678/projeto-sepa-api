package br.ufrn.imd.sepa.report;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufrn.imd.sepa.config.ClockConfig;
import br.ufrn.imd.sepa.entity.AtividadeColetiva;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.Projeto;
import br.ufrn.imd.sepa.entity.UsuarioAtendido;
import br.ufrn.imd.sepa.entity.Vinculo;
import br.ufrn.imd.sepa.enums.CategoriaAtividade;
import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import br.ufrn.imd.sepa.enums.VinculoUFRN;
import br.ufrn.imd.sepa.repository.ModalidadeRepository;
import br.ufrn.imd.sepa.repository.PessoaRepository;
import br.ufrn.imd.sepa.repository.UsuarioAtendidoRepository;
import br.ufrn.imd.sepa.repository.VinculoRepository;
import br.ufrn.imd.sepa.sessao.SessaoInterceptor;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.Set;
import java.util.UUID;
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
import org.springframework.transaction.annotation.Transactional;

/**
 * Roda numa transação desfeita no fim: nada fica no banco de dev. "Hoje" é 03/12/2031, um ano sem dados no banco de
 * dev, para que fichas e atividades que já existam lá não mudem os números.
 */
// Aqui o assunto é outro: a ficha é enviada sem prontuário (a regra é testada em SessionRecordControllerTest).
@SpringBootTest(properties = "sepa.monthly-form.require-session-records=false")
@AutoConfigureMockMvc
@Transactional
class ReportControllerTest {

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
    VinculoRepository links;

    @Autowired
    ModalidadeRepository modalities;

    @Autowired
    UsuarioAtendidoRepository serviceUsers;

    Pessoa reception;

    @BeforeEach
    void createReception() {
        reception = person("Recepção Relatório", Perfil.RECEPCAO, null);
    }

    @Test
    void receptionCannotAccessReports() throws Exception {
        mvc.perform(get("/api/reports/management").header(SessaoInterceptor.CABECALHO, id(reception)))
                .andExpect(status().isForbidden());
    }

    @Autowired
    EntityManager em;

    Pessoa manager;

    @BeforeEach
    void setUp() {
        manager = person("Gestão Teste", Perfil.GESTAO, null);
    }

    @Test
    void managementCountsValidatedSessionsAndUniqueUsersByCpf() throws Exception {
        seedNovember();

        mvc.perform(get("/api/reports/management" + period()).header(SessaoInterceptor.CABECALHO, id(manager)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coverage.lastValidatedReference").value("2031-11"))
                .andExpect(jsonPath("$.coverage.pendingForms").value(1))
                // Ana tem dois cadastros com o mesmo CPF: conta uma vez, em 2 modalidades
                .andExpect(jsonPath("$.attendance.uniqueUsers").value(2))
                .andExpect(jsonPath("$.attendance.sessions").value(4))
                .andExpect(jsonPath("$.attendance.usersByModalityCount[*].users").value(contains(1, 1, 0)))
                .andExpect(jsonPath("$.attendance.byModality[?(@.modality == 'PSICOTERAPIA')].sessions").value(contains(3)))
                .andExpect(jsonPath("$.attendance.byModality[?(@.modality == 'PSICOTERAPIA')].users").value(contains(2)))
                .andExpect(jsonPath("$.attendance.usersByUfrnLink.ALUNO").value(1))
                .andExpect(jsonPath("$.attendance.usersByUfrnLink.SERVIDOR").value(1))
                .andExpect(jsonPath("$.attendance.studentsByCourse[0].course").value("Psicologia"))
                .andExpect(jsonPath("$.attendance.sessionsByPractitionerLink.EXTENSAO").value(4))
                .andExpect(jsonPath("$.activities", hasSize(1)))
                .andExpect(jsonPath("$.activities[0].category").value("PALESTRA"))
                .andExpect(jsonPath("$.activities[0].participations").value(30));
    }

    @Test
    void modalityFilterKeepsHowManyModalitiesEachUserHas() throws Exception {
        seedNovember();

        mvc.perform(get("/api/reports/management" + period() + "&modality=GRUPO").header(SessaoInterceptor.CABECALHO, id(manager)))
                .andExpect(jsonPath("$.attendance.uniqueUsers").value(1))
                .andExpect(jsonPath("$.attendance.sessions").value(1))
                .andExpect(jsonPath("$.attendance.usersByModalityCount[*].users").value(contains(0, 1, 0)));
    }

    @Test
    void interactionsListActionsOutsideSepaAndSupervisionsGroupBySupervisorAndMonth() throws Exception {
        seedNovember();

        mvc.perform(get("/api/reports/interactions" + period()).header(SessaoInterceptor.CABECALHO, id(manager)))
                .andExpect(jsonPath("$.actionsOutsideSepa", hasSize(1)))
                .andExpect(jsonPath("$.actionsOutsideSepa[0].category").value("OFICINA"));

        mvc.perform(get("/api/reports/supervisions" + period()).header(SessaoInterceptor.CABECALHO, id(manager)))
                .andExpect(jsonPath("$.rows", hasSize(1)))
                .andExpect(jsonPath("$.rows[0].supervisorName").value("Supervisora Relatório"))
                .andExpect(jsonPath("$.rows[0].reference").value("2031-11"))
                .andExpect(jsonPath("$.rows[0].meetings").value(2))
                .andExpect(jsonPath("$.rows[0].participations").value(10));
    }

    @Test
    void exportsManagementReportAsPdfAttachment() throws Exception {
        seedNovember();

        mvc.perform(get("/api/reports/management/exportar" + period()).header(SessaoInterceptor.CABECALHO, id(manager)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("attachment")))
                .andExpect(result -> assertTrue(result.getResponse().getContentAsByteArray().length > 4))
                .andExpect(result -> assertTrue(new String(result.getResponse().getContentAsByteArray(), 0, 4,
                        java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF")));
    }

    @Test
    void periodMustBeInOrderAndOnlyManagementAndRegistryCanRead() throws Exception {
        mvc.perform(get("/api/reports/management?start=2031-11-30&end=2031-11-01").header(SessaoInterceptor.CABECALHO, id(manager)))
                .andExpect(status().isBadRequest());

        Pessoa registry = person("Registro Teste", Perfil.REGISTRO, null);
        mvc.perform(get("/api/reports/supervisions").header(SessaoInterceptor.CABECALHO, id(registry)))
                .andExpect(status().isOk());

        Pessoa practitioner = person("Atuante Curioso", Perfil.ATUANTE, null);
        mvc.perform(get("/api/reports/management").header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(status().isForbidden());
    }

    private String period() {
        return "?start=2031-11-01&end=2031-11-30";
    }

    /**
     * Novembro: uma ficha validada (Ana em psicoterapia e grupo, com dois cadastros de mesmo CPF; Caio em psicoterapia),
     * uma ficha só enviada (fica fora dos números) e atividades dentro, fora do SEPA e de supervisão.
     */
    private void seedNovember() throws Exception {
        Pessoa supervisor = person("Supervisora Relatório", Perfil.SUPERVISOR, null);
        Pessoa practitioner = person("Atuante Relatório", Perfil.ATUANTE, null);
        Pessoa latePractitioner = person("Atuante Sem Validação", Perfil.ATUANTE, null);

        UUID ana = serviceUser("Ana Relatório", "111.222.333-44", VinculoUFRN.ALUNO, "Psicologia");
        UUID anaAgain = serviceUser("Ana Relatório (2º cadastro)", "11122233344", VinculoUFRN.ALUNO, "Psicologia");
        UUID caio = serviceUser("Caio Relatório", null, VinculoUFRN.SERVIDOR, null);

        String formId = submitNovemberForm(practitioner, supervisor, """
                {"id":"r1","serviceUserId":"%s","modality":"PSICOTERAPIA","status":"SEGUE_EM_ATENDIMENTO","note":null,"dates":["2031-11-03","2031-11-10"]},
                {"id":"r2","serviceUserId":"%s","modality":"GRUPO","status":"SEGUE_EM_ATENDIMENTO","note":null,"dates":["2031-11-05"]},
                {"id":"r3","serviceUserId":"%s","modality":"PSICOTERAPIA","status":"SEGUE_EM_ATENDIMENTO","note":null,"dates":["2031-11-12"]}
                """.formatted(ana, anaAgain, caio));
        mvc.perform(post("/api/review/forms/{id}/validate", formId).header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(status().isOk());
        submitNovemberForm(latePractitioner, supervisor, """
                {"id":"r1","serviceUserId":"%s","modality":"PSICOTERAPIA","status":"SEGUE_EM_ATENDIMENTO","note":null,"dates":["2031-11-04"]}
                """.formatted(caio));

        Projeto ownProject = new Projeto();
        ownProject.setNome("Projeto Próprio Relatório");
        ownProject.setProprio(true);
        em.persist(ownProject);

        activity(CategoriaAtividade.PALESTRA, 30, true, null, null);
        activity(CategoriaAtividade.OFICINA, 12, false, null, null);
        // fora do SEPA, mas de projeto próprio: não entra no relatório do Interações
        activity(CategoriaAtividade.EVENTO, 40, false, null, ownProject);
        activity(CategoriaAtividade.SUPERVISAO, 5, true, supervisor, null);
        activity(CategoriaAtividade.SUPERVISAO, 5, true, supervisor, null);
    }

    private String submitNovemberForm(Pessoa practitioner, Pessoa supervisor, String rows) throws Exception {
        Vinculo link = new Vinculo();
        link.setPessoa(practitioner);
        link.setTipo(TipoVinculo.EXTENSAO);
        link.setSupervisor(supervisor);
        link.setDataInicio(LocalDate.of(2031, 3, 2));
        links.save(link);

        String saved = mvc.perform(put("/api/monthly-forms/{link}/2031-11", link.getId())
                        .header(SessaoInterceptor.CABECALHO, id(practitioner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"noSessions\":false,\"rows\":[" + rows + "]}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String formId = JsonPath.read(saved, "$.id");
        mvc.perform(post("/api/monthly-forms/{id}/submit", formId).header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(status().isOk());
        return formId;
    }

    private void activity(CategoriaAtividade category, int participations, boolean atSepa, Pessoa supervisor,
            Projeto project) {
        AtividadeColetiva activity = new AtividadeColetiva();
        activity.setData(LocalDate.of(2031, 11, 20));
        activity.setTitulo("Atividade de teste");
        activity.setCategoria(category);
        activity.setParticipacoes(participations);
        activity.setNoEspacoSEPA(atSepa);
        activity.setSupervisor(supervisor);
        activity.setProjeto(project);
        em.persist(activity);
    }

    private UUID serviceUser(String name, String cpf, VinculoUFRN ufrnLink, String course) {
        UsuarioAtendido user = new UsuarioAtendido();
        user.setPessoa(person(name, null, cpf));
        user.setVinculoUFRN(ufrnLink);
        user.setCurso(course);
        user.setModalidades(Set.of(modalities.findByTipo(ModalidadeTipo.PSICOTERAPIA).orElseThrow()));
        return serviceUsers.save(user).getId();
    }

    private Pessoa person(String name, Perfil profile, String cpf) {
        Pessoa p = new Pessoa();
        p.setNome(name);
        p.setPerfil(profile);
        p.setCpf(cpf);
        return people.save(p);
    }

    private static String id(Pessoa p) {
        return p.getId().toString();
    }
}
