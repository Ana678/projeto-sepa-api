package br.ufrn.imd.sepa.monthlyform;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.ufrn.imd.sepa.config.ClockConfig;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.Vinculo;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import br.ufrn.imd.sepa.repository.PessoaRepository;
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
import org.springframework.transaction.annotation.Transactional;

/**
 * Meses passados sem ficha aparecem em /me para a pessoa preencher atrasado. "Hoje" é 09/12/2026 (mês corrente: dezembro)
 * e as fichas passaram a ser feitas no sistema em outubro de 2026.
 */
@SpringBootTest(properties = {"spring.datasource.hikari.maximum-pool-size=2", "sepa.nada-consta.fichas-desde=2026-10"})
@AutoConfigureMockMvc
@Transactional
class MissingFormsTest {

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

    Pessoa supervisor;
    Pessoa practitioner;

    @BeforeEach
    void setUp() {
        supervisor = person("Supervisora Teste", Perfil.SUPERVISOR);
        practitioner = person("Atuante Teste", Perfil.ATUANTE);
    }

    @Test
    void pastMonthsWithoutFormStartAtTheSystemCutoffAndDisappearOnceSaved() throws Exception {
        // vínculo desde março, mas antes de outubro as fichas ficaram nas planilhas
        Vinculo link = link(LocalDate.of(2026, 3, 2), null);

        mvc.perform(get("/api/monthly-forms/me").header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentReference").value("2026-12"))
                .andExpect(jsonPath("$.missing", hasSize(2)))
                .andExpect(jsonPath("$.missing[0].linkId").value(link.getId().toString()))
                .andExpect(jsonPath("$.missing[0].reference").value("2026-10"))
                .andExpect(jsonPath("$.missing[0].deadline").value("2026-11-05"))
                .andExpect(jsonPath("$.missing[1].reference").value("2026-11"));

        // a ficha atrasada abre e salva normalmente
        mvc.perform(put("/api/monthly-forms/{link}/2026-10", link.getId())
                        .header(SessaoInterceptor.CABECALHO, id(practitioner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"noSessions":true,"noSessionsReason":"Sem atendimentos no mês","rows":[]}
                                """))
                .andExpect(status().isOk());

        mvc.perform(get("/api/monthly-forms/me").header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(jsonPath("$.missing", hasSize(1)))
                .andExpect(jsonPath("$.missing[0].reference").value("2026-11"));
    }

    @Test
    void linkStartAndEndLimitTheMissingMonths() throws Exception {
        link(LocalDate.of(2026, 11, 16), null);
        Vinculo ended = link(LocalDate.of(2026, 3, 2), LocalDate.of(2026, 10, 20));

        mvc.perform(get("/api/monthly-forms/me").header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(jsonPath("$.missing", hasSize(2)))
                .andExpect(jsonPath("$.missing[0].reference").value("2026-10"))
                .andExpect(jsonPath("$.missing[0].linkId").value(ended.getId().toString()))
                .andExpect(jsonPath("$.missing[1].reference").value("2026-11"));
    }

    private Pessoa person(String name, Perfil profile) {
        Pessoa p = new Pessoa();
        p.setNome(name);
        p.setPerfil(profile);
        return people.save(p);
    }

    private Vinculo link(LocalDate start, LocalDate end) {
        Vinculo v = new Vinculo();
        v.setPessoa(practitioner);
        v.setTipo(TipoVinculo.QUINTO_ANO);
        v.setSupervisor(supervisor);
        v.setDataInicio(start);
        v.setDataFim(end);
        return links.save(v);
    }

    private static String id(Pessoa p) {
        return p.getId().toString();
    }
}
