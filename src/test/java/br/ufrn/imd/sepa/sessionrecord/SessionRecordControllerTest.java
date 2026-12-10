package br.ufrn.imd.sepa.sessionrecord;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.ufrn.imd.sepa.config.ClockConfig;
import br.ufrn.imd.sepa.entity.FichaMensal;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.Vinculo;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.enums.StatusFicha;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import br.ufrn.imd.sepa.repository.FichaMensalRepository;
import br.ufrn.imd.sepa.repository.PessoaRepository;
import br.ufrn.imd.sepa.repository.UsuarioAtendidoRepository;
import br.ufrn.imd.sepa.repository.VinculoRepository;
import br.ufrn.imd.sepa.sessao.SessaoInterceptor;
import com.jayway.jsonpath.JsonPath;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Pool pequeno: cada classe de teste com relógio próprio abre um contexto e o Postgres de dev aceita 100 conexões. */
@SpringBootTest(properties = "spring.datasource.hikari.maximum-pool-size=2")
@AutoConfigureMockMvc
@Transactional
class SessionRecordControllerTest {

    /** "Hoje" é 03/12/2026. */
    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(ZonedDateTime.of(2026, 12, 3, 10, 0, 0, 0, ClockConfig.ZONE).toInstant(), ClockConfig.ZONE);
        }
    }

    static final String TEXT = "Sessão de acompanhamento. Trabalhada a organização da rotina da semana.";

    @Autowired
    MockMvc mvc;

    @Autowired
    PessoaRepository people;

    @Autowired
    VinculoRepository links;

    @Autowired
    UsuarioAtendidoRepository serviceUsers;

    @Autowired
    FichaMensalRepository forms;

    Pessoa supervisor;
    Pessoa otherSupervisor;
    Pessoa practitioner;
    Pessoa otherPractitioner;
    Pessoa registry;
    Pessoa reception;
    Vinculo link;

    @BeforeEach
    void setUp() {
        supervisor = person("Supervisora Teste", Perfil.SUPERVISOR);
        otherSupervisor = person("Outro Supervisor", Perfil.SUPERVISOR);
        practitioner = person("Atuante Teste", Perfil.ATUANTE);
        otherPractitioner = person("Outra Atuante", Perfil.ATUANTE);
        registry = person("Registro Teste", Perfil.REGISTRO);
        reception = person("Recepção Teste", Perfil.RECEPCAO);
        link = link(practitioner, supervisor);
    }

    @Test
    void receptionCannotAccessSessionRecords() throws Exception {
        mvc.perform(get("/api/session-records/me").header(SessaoInterceptor.CABECALHO, id(reception)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/review/session-records").header(SessaoInterceptor.CABECALHO, id(reception)))
                .andExpect(status().isForbidden());
    }

    @Test
    void fullCycleDraftSubmitReturnResubmitValidate() throws Exception {
        String formJson = saveNovemberForm(link, "2026-11-03", "2026-11-10");
        String sessionId = JsonPath.read(formJson, "$.rows[0].sessions[0].id");

        // sessões declaradas aparecem para registrar
        mvc.perform(get("/api/session-records/me").header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.records", hasSize(0)))
                .andExpect(jsonPath("$.sessionsWithoutRecord", hasSize(2)))
                .andExpect(jsonPath("$.sessionsWithoutRecord[0].date").value("2026-11-10"))
                .andExpect(jsonPath("$.sessionsWithoutRecord[0].supervisorName").value("Supervisora Teste"));

        String recordId = JsonPath.read(create(sessionId, "Rascunho curto.", false)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("RASCUNHO"))
                .andExpect(jsonPath("$.date").value("2026-11-03"))
                .andExpect(jsonPath("$.events[0].action").value("CRIADO"))
                .andReturn().getResponse().getContentAsString(), "$.id");

        // rascunho: o supervisor não vê
        mvc.perform(get("/api/review/session-records").header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/review/session-records/{id}", recordId).header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/monthly-forms/{link}/2026-11", link.getId()).header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(jsonPath("$.rows[0].sessions[0].recordStatus").value("RASCUNHO"))
                .andExpect(jsonPath("$.rows[0].sessions[1].recordStatus").doesNotExist());

        // texto curto não vai ao supervisor
        update(recordId, "Curto demais.", true, null).andExpect(status().isBadRequest());

        update(recordId, TEXT, true, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AGUARDANDO_SUPERVISOR"))
                .andExpect(jsonPath("$.events[1].action").value("ENVIADO"));

        // enviado: não dá mais para editar
        update(recordId, TEXT + " Mais.", false, null).andExpect(status().isConflict());

        mvc.perform(get("/api/review/session-records").header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].practitionerName").value("Atuante Teste"))
                .andExpect(jsonPath("$[0].text").value(TEXT));

        mvc.perform(post("/api/review/session-records/{id}/return", recordId)
                        .header(SessaoInterceptor.CABECALHO, id(supervisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"  Faltou o combinado para a próxima sessão.  \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DEVOLVIDO"))
                .andExpect(jsonPath("$.events[2].action").value("DEVOLVIDO"))
                .andExpect(jsonPath("$.events[2].authorName").value("Supervisora Teste"))
                .andExpect(jsonPath("$.events[2].comment").value("Faltou o combinado para a próxima sessão."));

        // devolvido: o supervisor não valida até o reenvio
        mvc.perform(post("/api/review/session-records/{id}/validate", recordId).header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(status().isConflict());

        update(recordId, TEXT + " Combinado manter a frequência semanal.", true, "Incluí o combinado.")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AGUARDANDO_SUPERVISOR"))
                .andExpect(jsonPath("$.events[3].action").value("REENVIADO"))
                .andExpect(jsonPath("$.events[3].comment").value("Incluí o combinado."));

        mvc.perform(post("/api/review/session-records/{id}/validate", recordId).header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALIDADO"))
                .andExpect(jsonPath("$.events", hasSize(5)))
                .andExpect(jsonPath("$.events[4].comment").doesNotExist());

        mvc.perform(get("/api/session-records/me").header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(jsonPath("$.records", hasSize(1)))
                .andExpect(jsonPath("$.records[0].status").value("VALIDADO"))
                .andExpect(jsonPath("$.sessionsWithoutRecord", hasSize(1)));
    }

    @Test
    void createAndSubmitAtOnceRecordsOnlyTheSubmission() throws Exception {
        String sessionId = JsonPath.read(saveNovemberForm(link, "2026-11-03"), "$.rows[0].sessions[0].id");
        create(sessionId, TEXT, true)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("AGUARDANDO_SUPERVISOR"))
                .andExpect(jsonPath("$.events", hasSize(1)))
                .andExpect(jsonPath("$.events[0].action").value("ENVIADO"));

        create(sessionId, TEXT, false).andExpect(status().isConflict());
    }

    @Test
    void blankTextIsRejected() throws Exception {
        String formJson = saveNovemberForm(link, "2026-11-03");
        String sessionId = JsonPath.read(formJson, "$.rows[0].sessions[0].id");
        create(sessionId, "   ", false).andExpect(status().isBadRequest());
        create(sessionId, null, false).andExpect(status().isBadRequest());
    }

    @Test
    void onlyTheAuthorAndThatLinksSupervisorCanRead() throws Exception {
        String sessionId = JsonPath.read(saveNovemberForm(link, "2026-11-03"), "$.rows[0].sessions[0].id");
        String recordId = JsonPath.read(create(sessionId, TEXT, true).andReturn().getResponse().getContentAsString(), "$.id");

        mvc.perform(get("/api/session-records/{id}", recordId).header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.text").value(TEXT));
        mvc.perform(get("/api/session-records/{id}", recordId).header(SessaoInterceptor.CABECALHO, id(otherPractitioner)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/session-records/me").header(SessaoInterceptor.CABECALHO, id(otherPractitioner)))
                .andExpect(jsonPath("$.records", hasSize(0)))
                .andExpect(jsonPath("$.sessionsWithoutRecord", hasSize(0)));
        create(sessionId, TEXT, false, otherPractitioner).andExpect(status().isNotFound());

        mvc.perform(get("/api/review/session-records/{id}", recordId).header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/review/session-records/{id}", recordId).header(SessaoInterceptor.CABECALHO, id(otherSupervisor)))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/review/session-records/{id}/validate", recordId).header(SessaoInterceptor.CABECALHO, id(otherSupervisor)))
                .andExpect(status().isNotFound());

        mvc.perform(get("/api/session-records/me").header(SessaoInterceptor.CABECALHO, id(registry)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/review/session-records").header(SessaoInterceptor.CABECALHO, id(registry)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/review/session-records").header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(status().isForbidden());
    }

    @Test
    void dualLinkRecordsGoOnlyToThatLinksSupervisor() throws Exception {
        Vinculo extension = link(practitioner, otherSupervisor);
        extension.setTipo(TipoVinculo.EXTENSAO);
        links.save(extension);

        String sessionId = JsonPath.read(saveNovemberForm(extension, "2026-11-05"), "$.rows[0].sessions[0].id");
        String recordId = JsonPath.read(create(sessionId, TEXT, true).andReturn().getResponse().getContentAsString(), "$.id");

        mvc.perform(get("/api/review/session-records").header(SessaoInterceptor.CABECALHO, id(otherSupervisor)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(recordId));
        mvc.perform(get("/api/review/session-records").header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/review/session-records/{id}", recordId).header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(status().isNotFound());
    }

    @Test
    void returnNeedsAComment() throws Exception {
        String sessionId = JsonPath.read(saveNovemberForm(link, "2026-11-03"), "$.rows[0].sessions[0].id");
        String recordId = JsonPath.read(create(sessionId, TEXT, true).andReturn().getResponse().getContentAsString(), "$.id");

        mvc.perform(post("/api/review/session-records/{id}/return", recordId)
                        .header(SessaoInterceptor.CABECALHO, id(supervisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void theFormCannotDropSessionsWhoseRecordWasSent() throws Exception {
        String formJson = saveNovemberForm(link, "2026-11-03", "2026-11-10");
        String rowId = JsonPath.read(formJson, "$.rows[0].id");
        String sent = JsonPath.read(formJson, "$.rows[0].sessions[0].id");
        String draft = JsonPath.read(formJson, "$.rows[0].sessions[1].id");
        create(sent, TEXT, true).andExpect(status().isCreated());
        create(draft, "Rascunho.", false).andExpect(status().isCreated());

        // retirar a data com prontuário enviado
        saveRow(link, "2026-11", rowId, firstServiceUser(), "PSICOTERAPIA", "2026-11-10")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].code").value("SESSION_HAS_RECORD"));
        // trocar a modalidade da linha
        saveRow(link, "2026-11", rowId, firstServiceUser(), "NEUROPSICOLOGIA", "2026-11-03", "2026-11-10")
                .andExpect(status().isUnprocessableContent());
        // retirar o usuário da ficha
        mvc.perform(put("/api/monthly-forms/{link}/2026-11", link.getId())
                        .header(SessaoInterceptor.CABECALHO, id(practitioner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"noSessions\":true,\"noSessionsReason\":\"Sem atendimentos.\",\"rows\":[]}"))
                .andExpect(status().isUnprocessableContent());

        // a data com rascunho pode sair (a tela avisa antes)
        saveRow(link, "2026-11", rowId, firstServiceUser(), "PSICOTERAPIA", "2026-11-03")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows[0].sessions", hasSize(1)));
        mvc.perform(get("/api/session-records/me").header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(jsonPath("$.records", hasSize(1)))
                .andExpect(jsonPath("$.records[0].status").value("AGUARDANDO_SUPERVISOR"));
    }

    @Test
    void supervisorFormViewHidesDrafts() throws Exception {
        String formJson = saveNovemberForm(link, "2026-11-03");
        String formId = JsonPath.read(formJson, "$.id");
        create(JsonPath.read(formJson, "$.rows[0].sessions[0].id"), "Rascunho.", false).andExpect(status().isCreated());

        mvc.perform(get("/api/review/forms/{id}", formId).header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.form.rows[0].sessions[0].recordId").doesNotExist())
                .andExpect(jsonPath("$.form.rows[0].sessions[0].recordStatus").doesNotExist());
    }

    @Test
    void formIsSubmittedOnlyWhenEverySessionHasASentRecord() throws Exception {
        String formJson = saveNovemberForm(link, "2026-11-03", "2026-11-10");
        String formId = JsonPath.read(formJson, "$.id");
        String firstSession = JsonPath.read(formJson, "$.rows[0].sessions[0].id");
        String secondSession = JsonPath.read(formJson, "$.rows[0].sessions[1].id");

        submitForm(formId)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[?(@.code == 'SESSION_RECORD_MISSING')].message").value("Sem prontuário: 03/11, 10/11. Clique na data para registrar."));

        create(firstSession, TEXT, true).andExpect(status().isCreated());
        String draftJson = create(secondSession, "Rascunho.", false).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        submitForm(formId)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[?(@.code == 'SESSION_RECORD_MISSING')]").isEmpty())
                .andExpect(jsonPath("$.errors[?(@.code == 'SESSION_RECORD_DRAFT')].message").value("Prontuário em rascunho: 10/11. Clique na data e envie o prontuário."));

        update(JsonPath.read(draftJson, "$.id"), TEXT, true, null).andExpect(status().isOk());
        submitForm(formId).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("AGUARDANDO_SUPERVISOR"));
    }

    @Test
    void draftsAreSubmittedTogetherAllOrNothing() throws Exception {
        String formJson = saveNovemberForm(link, "2026-11-03", "2026-11-10", "2026-11-17");
        String formId = JsonPath.read(formJson, "$.id");
        String sent = JsonPath.read(create(JsonPath.read(formJson, "$.rows[0].sessions[0].id"), TEXT, true)
                .andReturn().getResponse().getContentAsString(), "$.id");
        String draft = JsonPath.read(create(JsonPath.read(formJson, "$.rows[0].sessions[1].id"), TEXT, false)
                .andReturn().getResponse().getContentAsString(), "$.id");
        String shortDraft = JsonPath.read(create(JsonPath.read(formJson, "$.rows[0].sessions[2].id"), "Curto.", false)
                .andReturn().getResponse().getContentAsString(), "$.id");

        // um rascunho curto barra o lote inteiro e a mensagem diz qual
        submitDrafts(practitioner, draft, shortDraft)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("17/11")));
        mvc.perform(get("/api/session-records/{id}", draft).header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(jsonPath("$.status").value("RASCUNHO"));

        // o que já foi enviado não entra; de outra pessoa é 404
        submitDrafts(practitioner, sent, draft).andExpect(status().isConflict());
        submitDrafts(otherPractitioner, draft).andExpect(status().isNotFound());

        update(shortDraft, TEXT, false, null).andExpect(status().isOk());
        submitDrafts(practitioner, draft, shortDraft)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].status").value("AGUARDANDO_SUPERVISOR"))
                .andExpect(jsonPath("$[1].status").value("AGUARDANDO_SUPERVISOR"))
                .andExpect(jsonPath("$[1].events[1].action").value("ENVIADO"));

        submitForm(formId).andExpect(status().isOk());
    }

    @Test
    void validatingTheFormValidatesItsAwaitingRecordsButNotOverAReturnedOne() throws Exception {
        String formJson = saveNovemberForm(link, "2026-11-03", "2026-11-10");
        String formId = JsonPath.read(formJson, "$.id");
        String first = JsonPath.read(create(JsonPath.read(formJson, "$.rows[0].sessions[0].id"), TEXT, true)
                .andReturn().getResponse().getContentAsString(), "$.id");
        String second = JsonPath.read(create(JsonPath.read(formJson, "$.rows[0].sessions[1].id"), TEXT, true)
                .andReturn().getResponse().getContentAsString(), "$.id");
        submitForm(formId).andExpect(status().isOk());

        // um prontuário devolvido e não corrigido barra a validação da ficha
        mvc.perform(post("/api/review/session-records/{id}/return", second)
                        .header(SessaoInterceptor.CABECALHO, id(supervisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"Descreva a intervenção.\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/review/forms/{id}/validate", formId).header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("devolvidos")));

        update(second, TEXT + " Intervenção descrita.", true, null).andExpect(status().isOk());
        mvc.perform(post("/api/review/forms/{id}/validate", formId).header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.form.status").value("VALIDADA"));

        for (String recordId : List.of(first, second)) {
            mvc.perform(get("/api/session-records/{id}", recordId).header(SessaoInterceptor.CABECALHO, id(practitioner)))
                    .andExpect(jsonPath("$.status").value("VALIDADO"))
                    .andExpect(jsonPath("$.events[-1:].comment").value(org.hamcrest.Matchers.hasItem("Validado junto com a ficha do mês.")));
        }
    }

    @Test
    void supervisorValidatesTheFormOnlyWhenEverySessionHasASentRecord() throws Exception {
        String formJson = saveNovemberForm(link, "2026-11-03", "2026-11-10");
        String formId = JsonPath.read(formJson, "$.id");
        create(JsonPath.read(formJson, "$.rows[0].sessions[0].id"), TEXT, true).andExpect(status().isCreated());
        // ficha enviada antes de a regra do prontuário existir: 10/11 ficou sem
        FichaMensal form = forms.findById(UUID.fromString(formId)).orElseThrow();
        form.setStatus(StatusFicha.AGUARDANDO_SUPERVISOR);
        forms.saveAndFlush(form);

        mvc.perform(post("/api/review/forms/{id}/validate", formId).header(SessaoInterceptor.CABECALHO, id(supervisor)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("(10/11)")));

        // devolver continua possível: é o caminho para quem atendeu registrar o que falta
        mvc.perform(post("/api/review/forms/{id}/return", formId)
                        .header(SessaoInterceptor.CABECALHO, id(supervisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Falta o prontuário de 10/11.\"}"))
                .andExpect(status().isOk());
    }

    private ResultActions submitDrafts(Pessoa as, String... recordIds) throws Exception {
        String ids = String.join("\",\"", recordIds);
        return mvc.perform(post("/api/session-records/submit-drafts")
                .header(SessaoInterceptor.CABECALHO, id(as))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ids\":[\"" + ids + "\"]}"));
    }

    private ResultActions submitForm(String formId) throws Exception {
        return mvc.perform(post("/api/monthly-forms/{id}/submit", formId).header(SessaoInterceptor.CABECALHO, id(practitioner)));
    }

    private ResultActions create(String sessionId, String text, boolean submit) throws Exception {
        return create(sessionId, text, submit, practitioner);
    }

    private ResultActions create(String sessionId, String text, boolean submit, Pessoa as) throws Exception {
        return mvc.perform(post("/api/session-records")
                .header(SessaoInterceptor.CABECALHO, id(as))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"sessionId\":\"%s\",\"text\":%s,\"submit\":%s}".formatted(sessionId, json(text), submit)));
    }

    private ResultActions update(String recordId, String text, boolean submit, String reply) throws Exception {
        return mvc.perform(put("/api/session-records/{id}", recordId)
                .header(SessaoInterceptor.CABECALHO, id(practitioner))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\":%s,\"submit\":%s,\"reply\":%s}".formatted(json(text), submit, json(reply))));
    }

    private String saveNovemberForm(Vinculo link, String... dates) throws Exception {
        return saveForm(link, "2026-11", dates);
    }

    private String saveForm(Vinculo link, String reference, String... dates) throws Exception {
        return saveRow(link, reference, "tmp-1", firstServiceUser(), "PSICOTERAPIA", dates)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private ResultActions saveRow(Vinculo link, String reference, String rowId, String serviceUserId, String modality, String... dates)
            throws Exception {
        String dateList = String.join(",", java.util.Arrays.stream(dates).map(SessionRecordControllerTest::json).toList());
        String body = """
                {"noSessions":false,"rows":[{"id":"%s","serviceUserId":"%s","modality":"%s",
                "status":"SEGUE_EM_ATENDIMENTO","note":null,"dates":[%s]}]}
                """.formatted(rowId, serviceUserId, modality, dateList);
        return mvc.perform(put("/api/monthly-forms/{link}/{ref}", link.getId(), reference)
                .header(SessaoInterceptor.CABECALHO, id(practitioner))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private String firstServiceUser() {
        return serviceUsers.findAllByOrderByPessoaNomeAsc().getFirst().getId().toString();
    }

    private static String json(String value) {
        return value == null ? "null" : "\"" + value.replace("\"", "\\\"") + "\"";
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
