package br.ufrn.imd.sepa.serviceuser;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.ufrn.imd.sepa.config.ClockConfig;
import br.ufrn.imd.sepa.entity.Modalidade;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.UsuarioAtendido;
import br.ufrn.imd.sepa.entity.Vinculo;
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
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.UUID;
import java.util.stream.Collectors;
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
// Aqui o assunto é outro: a ficha é enviada sem prontuário (a regra é testada em SessionRecordControllerTest).
@SpringBootTest(properties = "sepa.monthly-form.require-session-records=false")
@AutoConfigureMockMvc
@Transactional
class ServiceUserCaseControllerTest {

    /** "Hoje" é 03/12/2026: a ficha de novembro ainda pode ser enviada. */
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
    ModalidadeRepository modalities;

    @Autowired
    UsuarioAtendidoRepository serviceUsers;

    @Autowired
    VinculoRepository links;

    Pessoa registry;
    Pessoa reception;

    @BeforeEach
    void setUp() {
        registry = person("Registro Teste", Perfil.REGISTRO);
        reception = person("Recepção Teste", Perfil.RECEPCAO);
    }

    @Test
    void listShowsTimeInServiceAndLimitAlerts() throws Exception {
        UUID near = serviceUser("Caso Perto", LocalDate.of(2026, 1, 20), ModalidadeTipo.PSICOTERAPIA);
        UUID over = serviceUser("Caso Vencido", LocalDate.of(2025, 10, 1), ModalidadeTipo.PLANTAO_PSICOLOGICO);
        UUID fresh = serviceUser("Caso Novo", LocalDate.of(2026, 9, 1), ModalidadeTipo.GRUPO);

        ResultActions result = mvc.perform(get("/api/service-users/cases").header(SessaoInterceptor.CABECALHO, id(registry)))
                .andExpect(status().isOk());

        result.andExpect(jsonPath(at(near, "limit")).value(contains("PERTO_DE_1_ANO")))
                .andExpect(jsonPath(at(near, "limitDate")).value(contains("2027-01-20")))
                .andExpect(jsonPath(at(near, "monthsInService")).value(contains(10)))
                .andExpect(jsonPath(at(over, "limit")).value(contains("PASSOU_DE_1_ANO")))
                .andExpect(jsonPath(at(fresh, "limit")).value(contains("NO_PRAZO")));
    }

    @Test
    void validatedFormsFillFirstSessionAndModalities() throws Exception {
        UUID user = serviceUser("Caso Só da Ficha", null, ModalidadeTipo.GRUPO);
        expectCase(user, "limit", "SEM_ATENDIMENTO");

        Pessoa supervisor = person("Supervisora Teste", Perfil.SUPERVISOR);
        Pessoa practitioner = person("Atuante Teste", Perfil.ATUANTE);
        String formId = submitNovemberForm(practitioner, supervisor, user);
        // enviada mas ainda não validada: não conta
        expectCase(user, "limit", "SEM_ATENDIMENTO");

        mvc.perform(post("/api/review/forms/{id}/validate", formId).header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(status().isOk());

        mvc.perform(get("/api/service-users/cases").header(SessaoInterceptor.CABECALHO, id(registry)))
                .andExpect(jsonPath(at(user, "firstSession")).value(contains("2026-11-03")))
                .andExpect(jsonPath(at(user, "modalities[*]")).value(contains("PSICOTERAPIA", "GRUPO")))
                .andExpect(jsonPath(at(user, "limit")).value(contains("NO_PRAZO")));
    }

    @Test
    void extensionMovesTheLimitToTwoYearsOnlyOnce() throws Exception {
        UUID user = serviceUser("Caso Vencido", LocalDate.of(2025, 10, 1), ModalidadeTipo.PSICOTERAPIA);
        String body = """
                {"authorizedBy":"Profa. Cynara","authorizedOn":"2026-12-01","reason":"Caso exige continuidade."}
                """;

        mvc.perform(post("/api/service-users/{id}/extension", user)
                        .header(SessaoInterceptor.CABECALHO, id(registry))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.limit").value("EM_PRORROGACAO"))
                .andExpect(jsonPath("$.limitDate").value("2027-10-01"))
                .andExpect(jsonPath("$.extension.authorizedBy").value("Profa. Cynara"))
                .andExpect(jsonPath("$.extension.registeredBy").value("Registro Teste"));

        mvc.perform(post("/api/service-users/{id}/extension", user)
                        .header(SessaoInterceptor.CABECALHO, id(registry))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void extensionNeedsWhoAuthorizedAPastDateAndASessionToExtend() throws Exception {
        UUID user = serviceUser("Caso Vencido", LocalDate.of(2025, 10, 1), ModalidadeTipo.PSICOTERAPIA);
        UUID withoutSessions = serviceUser("Caso Sem Sessão", null, ModalidadeTipo.PSICOTERAPIA);

        extend(user, "{\"authorizedBy\":\" \",\"authorizedOn\":\"2026-12-01\",\"reason\":\"Motivo\"}").andExpect(status().isBadRequest());
        extend(user, "{\"authorizedBy\":\"Coord.\",\"authorizedOn\":\"2026-12-04\",\"reason\":\"Motivo\"}").andExpect(status().isBadRequest());
        extend(withoutSessions, "{\"authorizedBy\":\"Coord.\",\"authorizedOn\":\"2026-12-01\",\"reason\":\"Motivo\"}")
                .andExpect(status().isConflict());
        extend(UUID.randomUUID(), "{\"authorizedBy\":\"Coord.\",\"authorizedOn\":\"2026-12-01\",\"reason\":\"Motivo\"}")
                .andExpect(status().isNotFound());
    }

    @Test
    void statusChangesUpdateTheCaseAndKeepTheHistory() throws Exception {
        UUID user = serviceUser("Caso Com Histórico", LocalDate.of(2026, 3, 10), ModalidadeTipo.PSICOTERAPIA);

        changeStatus(user, """
                {"outcome":"EM_ATENDIMENTO","secondOutcome":"ENCAMINHADO_EXTERNO","date":"2026-10-05",
                 "note":"Encaminhado à fonoaudiologia; segue na psicoterapia."}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("EM_ATENDIMENTO"))
                .andExpect(jsonPath("$.secondOutcome").value("ENCAMINHADO_EXTERNO"))
                .andExpect(jsonPath("$.limit").value("NO_PRAZO"));

        // alta encerra o caso: sai dos alertas do limite
        changeStatus(user, """
                {"outcome":"ENCERRADO_ALTA","date":"2026-12-01","note":"Alta combinada com a supervisora."}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.secondOutcome").doesNotExist())
                .andExpect(jsonPath("$.limit").value("ENCERRADO"));

        mvc.perform(get("/api/service-users/{id}/status-changes", user).header(SessaoInterceptor.CABECALHO, id(registry)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].outcome").value(contains("ENCERRADO_ALTA", "EM_ATENDIMENTO")))
                .andExpect(jsonPath("$[0].note").value("Alta combinada com a supervisora."))
                .andExpect(jsonPath("$[0].registeredBy").value("Registro Teste"));
    }

    @Test
    void statusChangeNeedsANoteAPastDateNotBeforeTheLastChangeAndTwoDifferentOutcomes() throws Exception {
        UUID user = serviceUser("Caso Validação", LocalDate.of(2026, 3, 10), ModalidadeTipo.PSICOTERAPIA);
        changeStatus(user, "{\"outcome\":\"SUSPENSO\",\"date\":\"2026-11-10\",\"note\":\"Férias do usuário.\"}")
                .andExpect(status().isOk());

        changeStatus(user, "{\"outcome\":\"EM_ATENDIMENTO\",\"date\":\"2026-12-01\",\"note\":\" \"}")
                .andExpect(status().isBadRequest());
        changeStatus(user, "{\"outcome\":\"EM_ATENDIMENTO\",\"date\":\"2026-12-04\",\"note\":\"Voltou.\"}")
                .andExpect(status().isBadRequest());
        changeStatus(user, "{\"outcome\":\"EM_ATENDIMENTO\",\"date\":\"2026-11-01\",\"note\":\"Voltou.\"}")
                .andExpect(status().isBadRequest());
        changeStatus(user, "{\"outcome\":\"SUSPENSO\",\"secondOutcome\":\"SUSPENSO\",\"date\":\"2026-12-01\",\"note\":\"Igual.\"}")
                .andExpect(status().isBadRequest());
        changeStatus(UUID.randomUUID(), "{\"outcome\":\"EM_ATENDIMENTO\",\"date\":\"2026-12-01\",\"note\":\"Voltou.\"}")
                .andExpect(status().isNotFound());
    }

    @Test
    void onlyTheRegistryOfficeSeesTheCases() throws Exception {
        Pessoa practitioner = person("Atuante Teste", Perfil.ATUANTE);
        mvc.perform(get("/api/service-users/cases").header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/service-users/cases").header(SessaoInterceptor.CABECALHO, id(reception)))
                .andExpect(status().isForbidden());
    }

    private ResultActions changeStatus(UUID user, String body) throws Exception {
        return mvc.perform(post("/api/service-users/{id}/status-changes", user)
                .header(SessaoInterceptor.CABECALHO, id(registry))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions extend(UUID user, String body) throws Exception {
        return mvc.perform(post("/api/service-users/{id}/extension", user)
                .header(SessaoInterceptor.CABECALHO, id(registry))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private void expectCase(UUID user, String field, String value) throws Exception {
        mvc.perform(get("/api/service-users/cases").header(SessaoInterceptor.CABECALHO, id(registry)))
                .andExpect(jsonPath(at(user, field)).value(contains(value)));
    }

    /** Campo do caso de um usuário na lista. */
    private static String at(UUID user, String field) {
        return "$[?(@.id == '%s')].%s".formatted(user, field);
    }

    private String submitNovemberForm(Pessoa practitioner, Pessoa supervisor, UUID user) throws Exception {
        Vinculo link = new Vinculo();
        link.setPessoa(practitioner);
        link.setTipo(TipoVinculo.QUINTO_ANO);
        link.setSupervisor(supervisor);
        link.setDataInicio(LocalDate.of(2026, 3, 2));
        links.save(link);

        String body = """
                {"noSessions":false,"rows":[{"id":"tmp-1","serviceUserId":"%s","modality":"PSICOTERAPIA",
                "status":"SEGUE_EM_ATENDIMENTO","note":null,"dates":["2026-11-03","2026-11-10"]}]}
                """.formatted(user);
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

    private UUID serviceUser(String name, LocalDate firstSession, ModalidadeTipo... types) {
        UsuarioAtendido user = new UsuarioAtendido();
        user.setPessoa(person(name, null));
        user.setVinculoUFRN(VinculoUFRN.ALUNO);
        user.setPrimeiroAtendimento(firstSession);
        user.setModalidades(Arrays.stream(types)
                .map(type -> modalities.findByTipo(type).orElseThrow())
                .collect(Collectors.<Modalidade>toSet()));
        return serviceUsers.save(user).getId();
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
