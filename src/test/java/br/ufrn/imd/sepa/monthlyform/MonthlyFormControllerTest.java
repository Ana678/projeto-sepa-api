package br.ufrn.imd.sepa.monthlyform;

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

/** Roda numa transação desfeita no fim: nada fica no banco de dev. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MonthlyFormControllerTest {

    /** "Hoje" é 18/11/2026, então a ficha corrente é a de novembro. */
    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(ZonedDateTime.of(2026, 11, 18, 10, 0, 0, 0, ClockConfig.ZONE).toInstant(), ClockConfig.ZONE);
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

    Pessoa practitioner;
    Pessoa otherPractitioner;
    Pessoa supervisor;
    Vinculo link;
    UUID serviceUserId;

    @BeforeEach
    void setUp() {
        supervisor = person("Supervisora Teste", Perfil.SUPERVISOR);
        practitioner = person("Atuante Teste", Perfil.ATUANTE);
        otherPractitioner = person("Outro Atuante", Perfil.ATUANTE);
        link = link(practitioner);
        link(otherPractitioner);
        serviceUserId = serviceUsers.findAllByOrderByPessoaNomeAsc().getFirst().getId();
    }

    @Test
    void neverSavedFormComesAsEmptyDraft() throws Exception {
        mvc.perform(get("/api/monthly-forms/{link}/2026-11", link.getId()).header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").doesNotExist())
                .andExpect(jsonPath("$.status").value("RASCUNHO"))
                .andExpect(jsonPath("$.deadline").value("2026-12-05"))
                .andExpect(jsonPath("$.editable").value(true));
    }

    @Test
    void saveSubmitAndLock() throws Exception {
        String saved = mvc.perform(put("/api/monthly-forms/{link}/2026-11", link.getId())
                        .header(SessaoInterceptor.CABECALHO, id(practitioner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("tmp-1", "2026-11-03", "2026-11-10")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.rows", hasSize(1)))
                .andExpect(jsonPath("$.rows[0].dates", hasSize(2)))
                .andReturn().getResponse().getContentAsString();
        String formId = JsonPath.read(saved, "$.id");
        String rowId = JsonPath.read(saved, "$.rows[0].id");

        // salvar de novo com o id real mantém a linha (merge, não recria)
        mvc.perform(put("/api/monthly-forms/{link}/2026-11", link.getId())
                        .header(SessaoInterceptor.CABECALHO, id(practitioner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(rowId, "2026-11-03", "2026-11-17")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows[0].id").value(rowId))
                .andExpect(jsonPath("$.rows[0].dates[1]").value("2026-11-17"));

        mvc.perform(post("/api/monthly-forms/{id}/submit", formId).header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AGUARDANDO_SUPERVISOR"))
                .andExpect(jsonPath("$.submittedAt").exists())
                .andExpect(jsonPath("$.editable").value(false));

        mvc.perform(put("/api/monthly-forms/{link}/2026-11", link.getId())
                        .header(SessaoInterceptor.CABECALHO, id(practitioner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(rowId, "2026-11-03")))
                .andExpect(status().isConflict());

        mvc.perform(get("/api/monthly-forms/me").header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentReference").value("2026-11"))
                .andExpect(jsonPath("$.links[0].currentForm.status").value("AGUARDANDO_SUPERVISOR"))
                .andExpect(jsonPath("$.history[0].sessionCount").value(2));
    }

    @Test
    void invalidFormIsNotSubmitted() throws Exception {
        String saved = mvc.perform(put("/api/monthly-forms/{link}/2026-11", link.getId())
                        .header(SessaoInterceptor.CABECALHO, id(practitioner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"noSessions\":false,\"rows\":[]}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String formId = JsonPath.read(saved, "$.id");

        mvc.perform(post("/api/monthly-forms/{id}/submit", formId).header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].target").value("general"))
                .andExpect(jsonPath("$.errors[0].code").value("NO_ROWS"));
    }

    @Test
    void repeatedDateOnSaveIs422NotA500() throws Exception {
        mvc.perform(put("/api/monthly-forms/{link}/2026-11", link.getId())
                        .header(SessaoInterceptor.CABECALHO, id(practitioner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("tmp-1", "2026-11-03", "2026-11-03")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].code").value("DUPLICATE_DATE"));
    }

    @Test
    void someoneElsesLinkIsNotFound() throws Exception {
        mvc.perform(get("/api/monthly-forms/{link}/2026-11", link.getId()).header(SessaoInterceptor.CABECALHO, id(otherPractitioner)))
                .andExpect(status().isNotFound());
    }

    @Test
    void supervisorCannotUseThePractitionerApi() throws Exception {
        mvc.perform(get("/api/monthly-forms/me").header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/service-users").header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(status().isForbidden());
    }

    @Test
    void futureMonthIsRejected() throws Exception {
        mvc.perform(get("/api/monthly-forms/{link}/2026-12", link.getId()).header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(status().isBadRequest());
    }

    private String body(String rowId, String... dates) {
        String dateList = String.join("\",\"", dates);
        return """
                {"noSessions":false,"rows":[{"id":"%s","serviceUserId":"%s","modality":"PSICOTERAPIA",
                "status":"SEGUE_EM_ATENDIMENTO","note":null,"dates":["%s"]}]}
                """.formatted(rowId, serviceUserId, dateList);
    }

    private Pessoa person(String name, Perfil profile) {
        Pessoa p = new Pessoa();
        p.setNome(name);
        p.setPerfil(profile);
        return people.save(p);
    }

    private Vinculo link(Pessoa owner) {
        Vinculo v = new Vinculo();
        v.setPessoa(owner);
        v.setTipo(TipoVinculo.QUINTO_ANO);
        v.setSupervisor(supervisor);
        v.setDataInicio(LocalDate.of(2026, 3, 2));
        return links.save(v);
    }

    private static String id(Pessoa p) {
        return p.getId().toString();
    }
}
