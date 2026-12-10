package br.ufrn.imd.sepa.review;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.ufrn.imd.sepa.config.ClockConfig;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.Vinculo;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import br.ufrn.imd.sepa.repository.PessoaRepository;
import br.ufrn.imd.sepa.repository.UsuarioAtendidoRepository;
import br.ufrn.imd.sepa.repository.VinculoRepository;
import br.ufrn.imd.sepa.sessao.SessaoInterceptor;
import com.jayway.jsonpath.JsonPath;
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
import org.springframework.transaction.annotation.Transactional;

/** Roda numa transação desfeita no fim: nada fica no banco de dev. */
// Aqui o assunto é outro: a ficha é enviada sem prontuário (a regra é testada em SessionRecordControllerTest).
@SpringBootTest(properties = "sepa.monthly-form.require-session-records=false")
@AutoConfigureMockMvc
@Transactional
class ReviewControllerTest {

    /** "Hoje" é 03/12/2026: a ficha corrente ainda é a de novembro e a validação vai até 15/12. */
    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(ZonedDateTime.of(2026, 12, 3, 10, 0, 0, 0, ClockConfig.ZONE).toInstant(), ClockConfig.ZONE);
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    PessoaRepository people;

    @Autowired
    VinculoRepository links;

    @Autowired
    UsuarioAtendidoRepository serviceUsers;

    Pessoa supervisor;
    Pessoa otherSupervisor;
    Pessoa practitioner;
    Pessoa latePractitioner;
    Pessoa reception;
    Vinculo link;

    @BeforeEach
    void setUp() {
        supervisor = person("Supervisora Teste", Perfil.SUPERVISOR);
        otherSupervisor = person("Outro Supervisor", Perfil.SUPERVISOR);
        practitioner = person("Atuante Teste", Perfil.ATUANTE);
        latePractitioner = person("Atuante Sem Ficha", Perfil.ATUANTE);
        reception = person("Recepção Teste", Perfil.RECEPCAO);
        link = link(practitioner, supervisor);
        link(latePractitioner, supervisor);
    }

    @Test
    void receptionCannotAccessMonthlyFormReview() throws Exception {
        mvc.perform(get("/api/review/queue").header(SessaoInterceptor.CABECALHO, id(reception)))
                .andExpect(status().isForbidden());
    }

    @Test
    void queueSplitsSubmittedFromNotSubmitted() throws Exception {
        String formId = submitNovemberForm();

        mvc.perform(get("/api/review/queue").header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentReference").value("2026-11"))
                .andExpect(jsonPath("$.currentReviewDeadline").value("2026-12-15"))
                .andExpect(jsonPath("$.toReview", hasSize(1)))
                .andExpect(jsonPath("$.toReview[0].id").value(formId))
                .andExpect(jsonPath("$.toReview[0].practitionerName").value("Atuante Teste"))
                .andExpect(jsonPath("$.toReview[0].sessionCount").value(2))
                .andExpect(jsonPath("$.notSubmitted", hasSize(1)))
                .andExpect(jsonPath("$.notSubmitted[0].practitionerName").value("Atuante Sem Ficha"))
                .andExpect(jsonPath("$.notSubmitted[0].status").doesNotExist());

        mvc.perform(get("/api/review/queue").header(SessaoInterceptor.CABECALHO, id(otherSupervisor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.toReview", hasSize(0)))
                .andExpect(jsonPath("$.notSubmitted", hasSize(0)));
    }

    @Test
    void validateLocksTheFormAndRecordsHistory() throws Exception {
        String formId = submitNovemberForm();

        mvc.perform(post("/api/review/forms/{id}/validate", formId).header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.form.status").value("VALIDADA"))
                .andExpect(jsonPath("$.form.editable").value(false))
                .andExpect(jsonPath("$.history[0].type").value("ENVIADA"))
                .andExpect(jsonPath("$.history[1].type").value("VALIDADA"))
                .andExpect(jsonPath("$.history[1].authorName").value("Supervisora Teste"));

        mvc.perform(post("/api/review/forms/{id}/validate", formId).header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(status().isConflict());

        mvc.perform(get("/api/monthly-forms/me").header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(jsonPath("$.links[0].currentForm.status").value("VALIDADA"));
    }

    @Test
    void returnWithRoomExceptionReopensTheFormForThePractitioner() throws Exception {
        String formId = submitNovemberForm();

        mvc.perform(post("/api/review/forms/{id}/return", formId)
                        .header(SessaoInterceptor.CABECALHO, id(supervisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"  Falta a sessão do dia 17.  \",\"roomsAllowedUntil\":\"2026-12-10\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.form.status").value("DEVOLVIDA"))
                .andExpect(jsonPath("$.form.returnReason").value("Falta a sessão do dia 17."))
                .andExpect(jsonPath("$.roomException.validUntil").value("2026-12-10"))
                .andExpect(jsonPath("$.roomException.supervisorName").value("Supervisora Teste"));

        mvc.perform(get("/api/monthly-forms/{link}/2026-11", link.getId()).header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(jsonPath("$.editable").value(true))
                .andExpect(jsonPath("$.returnReason").value("Falta a sessão do dia 17."));

        mvc.perform(get("/api/review/queue").header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(jsonPath("$.toReview", hasSize(0)))
                .andExpect(jsonPath("$.notSubmitted[0].practitionerName").value("Atuante Sem Ficha"))
                .andExpect(jsonPath("$.notSubmitted[1].status").value("DEVOLVIDA"));
    }

    @Test
    void returnWithoutRoomExceptionCreatesNone() throws Exception {
        String formId = submitNovemberForm();

        mvc.perform(post("/api/review/forms/{id}/return", formId)
                        .header(SessaoInterceptor.CABECALHO, id(supervisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Datas não batem com o SigSaúde.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roomException").doesNotExist());
    }

    @Test
    void returnNeedsAReasonAndAFutureDate() throws Exception {
        String formId = submitNovemberForm();

        mvc.perform(post("/api/review/forms/{id}/return", formId)
                        .header(SessaoInterceptor.CABECALHO, id(supervisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"   \"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/review/forms/{id}/return", formId)
                        .header(SessaoInterceptor.CABECALHO, id(supervisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Corrigir.\",\"roomsAllowedUntil\":\"2026-12-02\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void anotherSupervisorsFormIsNotFound() throws Exception {
        String formId = submitNovemberForm();

        mvc.perform(get("/api/review/forms/{id}", formId).header(SessaoInterceptor.CABECALHO, id(otherSupervisor)))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/review/forms/{id}/validate", formId).header(SessaoInterceptor.CABECALHO, id(otherSupervisor)))
                .andExpect(status().isNotFound());
    }

    @Test
    void dualLinkFormsGoEachToItsOwnSupervisorAndTheRoomExceptionIsPerPerson() throws Exception {
        Vinculo extension = link(practitioner, otherSupervisor);
        extension.setTipo(TipoVinculo.EXTENSAO);
        extension.setProjeto("Projeto Teste");
        links.save(extension);
        String internshipForm = submitNovemberForm();

        // o supervisor da extensão não recebe a ficha do estágio; só vê que a da extensão ainda não veio
        mvc.perform(get("/api/review/queue").header(SessaoInterceptor.CABECALHO, id(otherSupervisor)))
                .andExpect(jsonPath("$.toReview", hasSize(0)))
                .andExpect(jsonPath("$.notSubmitted", hasSize(1)))
                .andExpect(jsonPath("$.notSubmitted[0].linkId").value(extension.getId().toString()))
                .andExpect(jsonPath("$.notSubmitted[0].linkType").value("EXTENSAO"))
                .andExpect(jsonPath("$.notSubmitted[0].project").value("Projeto Teste"));

        mvc.perform(post("/api/review/forms/{id}/return", internshipForm)
                        .header(SessaoInterceptor.CABECALHO, id(supervisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Corrigir as datas.\",\"roomsAllowedUntil\":\"2026-12-10\"}"))
                .andExpect(status().isOk());

        String extensionForm = submitNovemberForm(extension);
        mvc.perform(get("/api/review/queue").header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(jsonPath("$.toReview", hasSize(0)));

        // a exceção foi dada no estágio, mas vale para a pessoa: aparece também na ficha da extensão
        mvc.perform(get("/api/review/forms/{id}", extensionForm).header(SessaoInterceptor.CABECALHO, id(otherSupervisor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linkType").value("EXTENSAO"))
                .andExpect(jsonPath("$.roomException.validUntil").value("2026-12-10"))
                .andExpect(jsonPath("$.roomException.supervisorName").value("Supervisora Teste"));
    }

    @Test
    void practitionerCannotUseTheReviewApi() throws Exception {
        mvc.perform(get("/api/review/queue").header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(status().isForbidden());
    }

    private String submitNovemberForm() throws Exception {
        return submitNovemberForm(link);
    }

    private String submitNovemberForm(Vinculo link) throws Exception {
        String body = """
                {"noSessions":false,"rows":[{"id":"tmp-1","serviceUserId":"%s","modality":"PSICOTERAPIA",
                "status":"SEGUE_EM_ATENDIMENTO","note":null,"dates":["2026-11-03","2026-11-10"]}]}
                """.formatted(serviceUsers.findAllByOrderByPessoaNomeAsc().getFirst().getId());
        String saved = mvc.perform(put("/api/monthly-forms/{link}/2026-11", link.getId())
                        .header(SessaoInterceptor.CABECALHO, id(practitioner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String formId = JsonPath.read(saved, "$.id");
        mvc.perform(post("/api/monthly-forms/{id}/submit", formId).header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(status().isOk());
        return formId;
    }

    private Pessoa person(String name, Perfil profile) {
        Pessoa p = new Pessoa();
        p.setNome(name);
        p.setPerfil(profile);
        return people.save(p);
    }

    private Vinculo link(Pessoa owner, Pessoa supervisedBy) {
        Vinculo v = new Vinculo();
        v.setPessoa(owner);
        v.setTipo(TipoVinculo.QUINTO_ANO);
        v.setSupervisor(supervisedBy);
        v.setDataInicio(LocalDate.of(2026, 3, 2));
        return links.save(v);
    }

    private static String id(Pessoa p) {
        return p.getId().toString();
    }
}
