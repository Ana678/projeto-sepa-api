package br.ufrn.imd.sepa.liberacao;

import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.ufrn.imd.sepa.config.ClockConfig;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.RetiradaChave;
import br.ufrn.imd.sepa.entity.Vinculo;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import br.ufrn.imd.sepa.repository.PessoaRepository;
import br.ufrn.imd.sepa.repository.RetiradaChaveRepository;
import br.ufrn.imd.sepa.repository.VinculoRepository;
import br.ufrn.imd.sepa.sessao.SessaoInterceptor;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Roda numa transação desfeita no fim: nada fica no banco de dev. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LiberacaoControllerTest {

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
    VinculoRepository links;

    @Autowired
    RetiradaChaveRepository pickups;

    Pessoa reception;
    Pessoa registry;
    Pessoa practitioner;

    @BeforeEach
    void setUp() {
        reception = person("Recepção Liberação", Perfil.RECEPCAO);
        registry = person("Registro Liberação", Perfil.REGISTRO);
        practitioner = person("Atuante Liberação", Perfil.ATUANTE);

        Vinculo link = new Vinculo();
        link.setPessoa(practitioner);
        link.setTipo(TipoVinculo.QUARTO_ANO);
        link.setProjeto("Projeto Acolher");
        link.setDataInicio(LocalDate.of(2031, 3, 2));
        links.save(link);

        RetiradaChave pickup = new RetiradaChave();
        pickup.setPessoa(practitioner);
        pickup.setRetiradaEm(LocalDateTime.of(2031, 12, 1, 14, 0));
        pickup.setVerificadaEm(LocalDateTime.of(2031, 12, 1, 14, 0));
        pickups.save(pickup);
    }

    @Test
    void recepcaoVeSoNomeVinculoESituacao() throws Exception {
        mvc.perform(get("/api/liberacao/" + practitioner.getId()).header(SessaoInterceptor.CABECALHO, id(reception)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Atuante Liberação"))
                .andExpect(jsonPath("$.situacao").value("LIBERADO"))
                .andExpect(jsonPath("$.vinculos[0].tipo").value("QUARTO_ANO"))
                .andExpect(jsonPath("$.vinculos[0].projeto").value("Projeto Acolher"))
                .andExpect(jsonPath("$", not(hasKey("ultimaRetirada"))))
                .andExpect(jsonPath("$", not(hasKey("prazoRegularizacao"))))
                .andExpect(jsonPath("$", not(hasKey("declarouAtendimento"))));

        mvc.perform(get("/api/liberacao").header(SessaoInterceptor.CABECALHO, id(reception)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]", not(hasKey("ultimaRetirada"))))
                .andExpect(jsonPath("$[0]", not(hasKey("declarouAtendimento"))));
    }

    @Test
    void registroContinuaVendoRetiradasEDeclaracoes() throws Exception {
        mvc.perform(get("/api/liberacao/" + practitioner.getId()).header(SessaoInterceptor.CABECALHO, id(registry)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ultimaRetirada").value("2031-12-01T14:00:00"))
                .andExpect(jsonPath("$.prazoRegularizacao").value("2031-12-16"))
                .andExpect(jsonPath("$.declarouAtendimento").value(false));
    }

    @Test
    void atuanteNaoConsultaALiberacaoDeOutros() throws Exception {
        mvc.perform(get("/api/liberacao").header(SessaoInterceptor.CABECALHO, id(practitioner)))
                .andExpect(status().isForbidden());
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
