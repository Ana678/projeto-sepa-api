package br.ufrn.imd.sepa.nadaconsta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.ufrn.imd.sepa.config.ClockConfig;
import br.ufrn.imd.sepa.entity.FichaMensal;
import br.ufrn.imd.sepa.entity.HistoricoNadaConsta;
import br.ufrn.imd.sepa.entity.HistoricoVinculoNadaConsta;
import br.ufrn.imd.sepa.entity.PendenciaNadaConsta;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.Vinculo;
import br.ufrn.imd.sepa.enums.OrigemPendencia;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.enums.StatusFicha;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import br.ufrn.imd.sepa.repository.FichaMensalRepository;
import br.ufrn.imd.sepa.repository.HistoricoNadaConstaRepository;
import br.ufrn.imd.sepa.repository.PessoaRepository;
import br.ufrn.imd.sepa.repository.VinculoRepository;
import br.ufrn.imd.sepa.sessao.SessaoInterceptor;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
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

@SpringBootTest(properties = {"spring.datasource.hikari.maximum-pool-size=2", "sepa.nada-consta.fichas-desde=2026-10"})
@AutoConfigureMockMvc
@Transactional
class NadaConstaControllerTest {

    /** "Hoje" é 09/12/2026: o mês de referência é dezembro. */
    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(ZonedDateTime.of(2026, 12, 9, 10, 0, 0, 0, ClockConfig.ZONE).toInstant(), ClockConfig.ZONE);
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    PessoaRepository people;

    @Autowired
    VinculoRepository links;

    @Autowired
    FichaMensalRepository forms;

    @Autowired
    HistoricoNadaConstaRepository histories;

    Pessoa registry;
    Pessoa supervisor;
    Pessoa student;
    Vinculo link;

    @BeforeEach
    void setUp() {
        registry = person("Registro Teste", Perfil.REGISTRO);
        supervisor = person("Supervisora Teste", Perfil.SUPERVISOR);
        student = person("Discente Teste", Perfil.ATUANTE);
        link = link(student, LocalDate.of(2026, 3, 2), LocalDate.of(2026, 12, 18));
    }

    @Test
    void everyMonthSinceTheSystemNeedsAValidatedFormBeforeIssuing() throws Exception {
        form(link, 2026, 10, StatusFicha.VALIDADA);
        form(link, 2026, 11, StatusFicha.DEVOLVIDA);

        nadaConsta(student)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.podeEmitir").value(false))
                .andExpect(jsonPath("$.totalPendencias").value(2))
                .andExpect(jsonPath("$.anos", hasSize(1)))
                .andExpect(jsonPath("$.anos[0].ano").value(2026))
                .andExpect(jsonPath("$.anos[0].vinculos[0].tipo").value("QUINTO_ANO"))
                .andExpect(jsonPath("$.anos[0].vinculos[0].supervisor").value("Supervisora Teste"))
                // outubro validada; novembro devolvida; dezembro (mês de referência) nem começou: os meses antes de outubro eram em planilha
                .andExpect(jsonPath("$.anos[0].pendencias[0].referencia").value("2026-11"))
                .andExpect(jsonPath("$.anos[0].pendencias[0].situacaoFicha").value("DEVOLVIDA"))
                .andExpect(jsonPath("$.anos[0].pendencias[0].descricao").value("Ficha de novembro de 2026 devolvida para correção"))
                .andExpect(jsonPath("$.anos[0].pendencias[1].referencia").value("2026-12"))
                .andExpect(jsonPath("$.anos[0].pendencias[1].situacaoFicha").doesNotExist())
                .andExpect(jsonPath("$.anos[0].pendencias[1].descricao").value("Ficha de dezembro de 2026 não enviada"));

        issue(student).andExpect(status().isConflict());

        validateAll();
        form(link, 2026, 12, StatusFicha.VALIDADA);

        nadaConsta(student).andExpect(jsonPath("$.podeEmitir").value(true)).andExpect(jsonPath("$.totalPendencias").value(0));
        byte[] pdf = issue(student)
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"nada-consta.pdf\""))
                .andReturn().getResponse().getContentAsByteArray();
        String text = new String(pdf, StandardCharsets.ISO_8859_1);
        assertThat(text).startsWith("%PDF-1.4").endsWith("%%EOF\n").contains("NADA CONSTA", "Discente Teste",
                "2026: Estágio - 5º ano, supervisão de Supervisora Teste, de 02/03/2026 a", "18/12/2026",
                "Natal, 9 de dezembro de 2026.");
    }

    @Test
    void recordedPendenciesFromEarlierYearsBlockUntilResolved() throws Exception {
        form(link, 2026, 10, StatusFicha.VALIDADA);
        form(link, 2026, 11, StatusFicha.VALIDADA);
        form(link, 2026, 12, StatusFicha.VALIDADA);
        Vinculo old = link(student, LocalDate.of(2025, 3, 3), LocalDate.of(2025, 12, 19));
        UUID pendencyId = recordedPendency(old, 2025, OrigemPendencia.SIGSAUDE, "Prontuário não finalizado no SigSaúde");

        nadaConsta(student)
                .andExpect(jsonPath("$.anos[*].ano").value(org.hamcrest.Matchers.contains(2026, 2025)))
                .andExpect(jsonPath("$.anos[0].pendencias", hasSize(0)))
                .andExpect(jsonPath("$.anos[1].pendencias[0].id").value(pendencyId.toString()))
                .andExpect(jsonPath("$.anos[1].pendencias[0].origem").value("SIGSAUDE"))
                .andExpect(jsonPath("$.podeEmitir").value(false));

        resolve(student, pendencyId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anos[1].pendencias", hasSize(0)))
                .andExpect(jsonPath("$.podeEmitir").value(true));
        resolve(student, pendencyId).andExpect(status().isConflict());

        Pessoa other = person("Outra Discente", Perfil.ATUANTE);
        link(other, LocalDate.of(2026, 3, 2), null);
        resolve(other, pendencyId).andExpect(status().isNotFound());
    }

    @Test
    void sipacIsMarkedPerYearOfTheHistory() throws Exception {
        sipac(student, 2026, true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anos[0].ano").value(2026))
                .andExpect(jsonPath("$.anos[0].inseridoSipac").value(true));
        // a marcação não esconde pendência: o ano continua com o que falta
        nadaConsta(student).andExpect(jsonPath("$.anos[0].inseridoSipac").value(true)).andExpect(jsonPath("$.podeEmitir").value(false));

        sipac(student, 2026, false).andExpect(jsonPath("$.anos[0].inseridoSipac").value(false));
        sipac(student, 2020, true).andExpect(status().isBadRequest());
        mvc.perform(patch("/api/nada-consta/{id}/sipac", student.getId())
                        .header(SessaoInterceptor.CABECALHO, registry.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ano\":2026}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listShowsEachStudentWithYearsAndPendencies() throws Exception {
        String json = mvc.perform(get("/api/nada-consta").header(SessaoInterceptor.CABECALHO, registry.getId().toString()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Object> mine = JsonPath.read(json, "$[?(@.pessoaId == '%s')]".formatted(student.getId()));
        assertThat(mine).hasSize(1);
        assertThat(JsonPath.<List<Integer>>read(json, "$[?(@.pessoaId == '%s')].anos[*]".formatted(student.getId()))).containsExactly(2026);
        assertThat(JsonPath.<List<Integer>>read(json, "$[?(@.pessoaId == '%s')].totalPendencias".formatted(student.getId())))
                .containsExactly(3);
        assertThat(JsonPath.<List<Object>>read(json, "$[?(@.pessoaId == '%s')]".formatted(supervisor.getId()))).isEmpty();
    }

    @Test
    void onlyTheRegistryOfficeAndOnlyForStudents() throws Exception {
        mvc.perform(get("/api/nada-consta/{id}", student.getId()).header(SessaoInterceptor.CABECALHO, student.getId().toString()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/nada-consta/{id}", student.getId()).header(SessaoInterceptor.CABECALHO, supervisor.getId().toString()))
                .andExpect(status().isForbidden());
        nadaConsta(supervisor).andExpect(status().isNotFound());
        mvc.perform(get("/api/nada-consta/{id}", UUID.randomUUID()).header(SessaoInterceptor.CABECALHO, registry.getId().toString()))
                .andExpect(status().isNotFound());
    }

    private ResultActions nadaConsta(Pessoa who) throws Exception {
        return mvc.perform(get("/api/nada-consta/{id}", who.getId()).header(SessaoInterceptor.CABECALHO, registry.getId().toString()));
    }

    private ResultActions issue(Pessoa who) throws Exception {
        return mvc.perform(post("/api/nada-consta/{id}/emitir", who.getId()).header(SessaoInterceptor.CABECALHO, registry.getId().toString()));
    }

    private ResultActions resolve(Pessoa who, UUID pendencyId) throws Exception {
        return mvc.perform(post("/api/nada-consta/{id}/pendencias/{p}/resolver", who.getId(), pendencyId)
                .header(SessaoInterceptor.CABECALHO, registry.getId().toString()));
    }

    private ResultActions sipac(Pessoa who, int year, boolean inserted) throws Exception {
        return mvc.perform(patch("/api/nada-consta/{id}/sipac", who.getId())
                .header(SessaoInterceptor.CABECALHO, registry.getId().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ano\":%d,\"inserido\":%s}".formatted(year, inserted)));
    }

    private void validateAll() {
        forms.findByVinculoPessoaIdOrderByReferenciaDesc(student.getId()).forEach(form -> {
            form.setStatus(StatusFicha.VALIDADA);
            forms.saveAndFlush(form);
        });
    }

    private void form(Vinculo owner, int year, int month, StatusFicha status) {
        FichaMensal form = new FichaMensal();
        form.setVinculo(owner);
        form.setReferencia(LocalDate.of(year, month, 1));
        form.setStatus(status);
        form.setLinhas(new ArrayList<>());
        forms.saveAndFlush(form);
    }

    private UUID recordedPendency(Vinculo owner, int year, OrigemPendencia origin, String description) {
        HistoricoNadaConsta history = new HistoricoNadaConsta();
        history.setPessoa(owner.getPessoa());
        history.setAno(year);
        history.setInseridoSipac(false);
        HistoricoVinculoNadaConsta historyLink = new HistoricoVinculoNadaConsta();
        historyLink.setHistorico(history);
        historyLink.setVinculo(owner);
        PendenciaNadaConsta pendency = new PendenciaNadaConsta();
        pendency.setHistoricoVinculo(historyLink);
        pendency.setOrigem(origin);
        pendency.setDescricao(description);
        historyLink.setPendencias(new ArrayList<>(List.of(pendency)));
        history.setVinculos(new ArrayList<>(List.of(historyLink)));
        histories.saveAndFlush(history);
        return pendency.getId();
    }

    private Pessoa person(String name, Perfil profile) {
        Pessoa p = new Pessoa();
        p.setNome(name);
        p.setPerfil(profile);
        return people.save(p);
    }

    private Vinculo link(Pessoa owner, LocalDate start, LocalDate end) {
        Vinculo v = new Vinculo();
        v.setPessoa(owner);
        v.setTipo(TipoVinculo.QUINTO_ANO);
        v.setSupervisor(supervisor);
        v.setDataInicio(start);
        v.setDataFim(end);
        return links.save(v);
    }
}
