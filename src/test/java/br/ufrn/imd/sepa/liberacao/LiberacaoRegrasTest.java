package br.ufrn.imd.sepa.liberacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.ufrn.imd.sepa.config.ClockConfig;
import br.ufrn.imd.sepa.entity.ExcecaoSupervisor;
import br.ufrn.imd.sepa.entity.FichaMensal;
import br.ufrn.imd.sepa.entity.LinhaFicha;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.RetiradaChave;
import br.ufrn.imd.sepa.entity.SessaoFicha;
import br.ufrn.imd.sepa.entity.UsuarioAtendido;
import br.ufrn.imd.sepa.entity.Vinculo;
import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.enums.SituacaoMes;
import br.ufrn.imd.sepa.enums.StatusFicha;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import br.ufrn.imd.sepa.enums.VinculoUFRN;
import br.ufrn.imd.sepa.repository.ModalidadeRepository;
import br.ufrn.imd.sepa.sessao.SessaoInterceptor;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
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

/**
 * Regras de liberação de salas aplicadas de ponta a ponta (banco, serviço e API).
 * Roda numa transação desfeita no fim: nada fica no banco de dev.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LiberacaoRegrasTest {

    /** "Hoje" é 03/12/2031: até o dia 15 vale a ficha de novembro. */
    static final LocalDate TODAY = LocalDate.of(2031, 12, 3);
    static final LocalDate NOVEMBER = LocalDate.of(2031, 11, 1);
    static final LocalDate DECEMBER = LocalDate.of(2031, 12, 1);

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(ZonedDateTime.of(TODAY.atTime(10, 0), ClockConfig.ZONE).toInstant(), ClockConfig.ZONE);
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    EntityManager em;

    @Autowired
    ModalidadeRepository modalities;

    @Autowired
    LiberacaoService service;

    Pessoa registry;
    Pessoa supervisor;
    Pessoa practitioner;

    @BeforeEach
    void setUp() {
        registry = person("Registro Regras", Perfil.REGISTRO);
        supervisor = person("Supervisora Regras", Perfil.SUPERVISOR);
        practitioner = person("Atuante Regras", Perfil.ATUANTE);
    }

    @Nested
    class DuploVinculo {

        @Test
        void fichaDevolvidaNumVinculoBloqueiaAPessoa() throws Exception {
            form(link(TipoVinculo.QUINTO_ANO), NOVEMBER, StatusFicha.VALIDADA);
            form(link(TipoVinculo.EXTENSAO), NOVEMBER, StatusFicha.DEVOLVIDA);

            clearance()
                    .andExpect(jsonPath("$.situacao").value("BLOQUEADO"))
                    .andExpect(jsonPath("$.vinculos.length()").value(2))
                    .andExpect(jsonPath("$.vinculos[?(@.situacao == 'LIBERADO')]").exists())
                    .andExpect(jsonPath("$.vinculos[?(@.situacao == 'BLOQUEADO')]").exists());
            pickUpKey().andExpect(status().isConflict());
        }

        @Test
        void fichaAguardandoNumVinculoDeixaAPessoaAguardando() throws Exception {
            form(link(TipoVinculo.QUINTO_ANO), NOVEMBER, StatusFicha.VALIDADA);
            form(link(TipoVinculo.EXTENSAO), NOVEMBER, StatusFicha.AGUARDANDO_SUPERVISOR);

            clearance()
                    .andExpect(jsonPath("$.situacao").value("AGUARDANDO"))
                    .andExpect(jsonPath("$.orientacao").value(
                            "Não liberar a chave. Orientar a pessoa a procurar o supervisor."));
        }

        @Test
        void doisVinculosValidadosLiberam() throws Exception {
            form(link(TipoVinculo.QUINTO_ANO), NOVEMBER, StatusFicha.VALIDADA);
            form(link(TipoVinculo.EXTENSAO), NOVEMBER, StatusFicha.VALIDADA);

            clearance().andExpect(jsonPath("$.situacao").value("LIBERADO"));
            pickUpKey().andExpect(status().isCreated());
        }

        @Test
        void vinculoEncerradoNaoEntraNaConta() throws Exception {
            form(link(TipoVinculo.QUINTO_ANO), NOVEMBER, StatusFicha.VALIDADA);
            Vinculo ended = link(TipoVinculo.EXTENSAO);
            ended.setDataFim(TODAY.minusDays(1));
            form(ended, NOVEMBER, StatusFicha.DEVOLVIDA);

            clearance()
                    .andExpect(jsonPath("$.situacao").value("LIBERADO"))
                    .andExpect(jsonPath("$.vinculos.length()").value(1));
        }
    }

    @Nested
    class ExcecaoDoSupervisor {

        @Test
        void excecaoVencidaNaoLiberaFichaDevolvida() throws Exception {
            form(link(TipoVinculo.QUINTO_ANO), NOVEMBER, StatusFicha.DEVOLVIDA);
            exception(TODAY.minusDays(1));

            clearance().andExpect(jsonPath("$.situacao").value("BLOQUEADO"));
            pickUpKey().andExpect(status().isConflict());
        }

        @Test
        void excecaoValidaAteHojeLiberaFichaDevolvida() throws Exception {
            form(link(TipoVinculo.QUINTO_ANO), NOVEMBER, StatusFicha.DEVOLVIDA);
            exception(TODAY);

            clearance()
                    .andExpect(jsonPath("$.situacao").value("EXCECAO"))
                    .andExpect(jsonPath("$.orientacao").value("Pode liberar a chave por exceção do supervisor."));
            pickUpKey().andExpect(status().isCreated());
        }

        @Test
        void excecaoValidaTambemCobreOPrazoDe15Dias() throws Exception {
            form(link(TipoVinculo.QUINTO_ANO), NOVEMBER, StatusFicha.VALIDADA);
            keyPickup(TODAY.minusDays(20));
            exception(TODAY.plusDays(5));

            clearance().andExpect(jsonPath("$.situacao").value("EXCECAO"));
        }

        @Test
        void excecaoSemPendenciaNaoMudaASituacao() throws Exception {
            form(link(TipoVinculo.QUINTO_ANO), NOVEMBER, StatusFicha.VALIDADA);
            exception(TODAY.plusDays(5));

            clearance().andExpect(jsonPath("$.situacao").value("LIBERADO"));
        }
    }

    @Nested
    class FichaDoMes {

        @Test
        void fichaDevolvidaBloqueiaEMandaProcurarORegistro() throws Exception {
            form(link(TipoVinculo.QUARTO_ANO), NOVEMBER, StatusFicha.DEVOLVIDA);

            clearance()
                    .andExpect(jsonPath("$.situacao").value("BLOQUEADO"))
                    .andExpect(jsonPath("$.orientacao").value(
                            "Não liberar a chave. Orientar a pessoa a procurar o Registro."));
        }

        @Test
        void naoEnviarSemRetirarChaveNaoBloqueia() throws Exception {
            link(TipoVinculo.QUARTO_ANO);

            clearance().andExpect(jsonPath("$.situacao").value("LIBERADO"));
        }

        @Test
        void ateODia15ValeAFichaDoMesAnterior() throws Exception {
            Vinculo link = link(TipoVinculo.QUARTO_ANO);
            form(link, NOVEMBER, StatusFicha.VALIDADA);
            form(link, DECEMBER, StatusFicha.DEVOLVIDA);

            clearance().andExpect(jsonPath("$.situacao").value("LIBERADO"));
        }

        @Test
        void pessoaSemVinculoAtivoNaoRetiraChave() throws Exception {
            pickUpKey().andExpect(status().isConflict());
        }
    }

    @Nested
    class RetiradaSemDeclarar {

        @Test
        void bloqueiaPassados15DiasDaRetirada() throws Exception {
            form(link(TipoVinculo.QUINTO_ANO), NOVEMBER, StatusFicha.VALIDADA);
            keyPickup(TODAY.minusDays(16));

            clearance()
                    .andExpect(jsonPath("$.situacao").value("BLOQUEADO"))
                    .andExpect(jsonPath("$.declarouAtendimento").value(false))
                    .andExpect(jsonPath("$.prazoRegularizacao").value(TODAY.minusDays(1).toString()));
            pickUpKey().andExpect(status().isConflict());
        }

        @Test
        void noDia15AindaEstaNoPrazo() throws Exception {
            form(link(TipoVinculo.QUINTO_ANO), NOVEMBER, StatusFicha.VALIDADA);
            keyPickup(TODAY.minusDays(15));

            clearance()
                    .andExpect(jsonPath("$.situacao").value("LIBERADO"))
                    .andExpect(jsonPath("$.prazoRegularizacao").value(TODAY.toString()));
        }

        @Test
        void declararOAtendimentoDoDiaDesbloqueia() throws Exception {
            LocalDate pickupDay = TODAY.minusDays(20);
            form(link(TipoVinculo.QUINTO_ANO), NOVEMBER, StatusFicha.VALIDADA, pickupDay);
            keyPickup(pickupDay);

            clearance()
                    .andExpect(jsonPath("$.situacao").value("LIBERADO"))
                    .andExpect(jsonPath("$.declarouAtendimento").value(true));
        }

        @Test
        void atendimentoDeclaradoEmOutroDiaNaoConta() throws Exception {
            LocalDate pickupDay = TODAY.minusDays(20);
            form(link(TipoVinculo.QUINTO_ANO), NOVEMBER, StatusFicha.VALIDADA, pickupDay.plusDays(1));
            keyPickup(pickupDay);

            clearance().andExpect(jsonPath("$.situacao").value("BLOQUEADO"));
        }

        @Test
        void declaracaoNoRascunhoJaConta() throws Exception {
            Vinculo link = link(TipoVinculo.QUINTO_ANO);
            form(link, NOVEMBER, StatusFicha.VALIDADA);
            form(link, DECEMBER, StatusFicha.RASCUNHO, TODAY.minusDays(1));
            keyPickup(TODAY.minusDays(1));

            clearance().andExpect(jsonPath("$.declarouAtendimento").value(true));
        }

        @Test
        void valeSoARetiradaMaisRecente() throws Exception {
            LocalDate declaredDay = TODAY.minusDays(5);
            form(link(TipoVinculo.QUINTO_ANO), NOVEMBER, StatusFicha.VALIDADA, declaredDay);
            keyPickup(TODAY.minusDays(25));
            keyPickup(declaredDay);

            clearance().andExpect(jsonPath("$.situacao").value("LIBERADO"));
        }

        @Test
        void verificacaoDiariaMarcaARetiradaComoBloqueada() {
            form(link(TipoVinculo.QUINTO_ANO), NOVEMBER, StatusFicha.VALIDADA);
            RetiradaChave pickup = keyPickup(TODAY.minusDays(16));

            service.recalcularBloqueiosDiarios();

            assertThat(pickup.isBloqueada()).isTrue();
            assertThat(pickup.getVerificadaEm()).isEqualTo(TODAY.atTime(10, 0));
        }
    }

    private ResultActions clearance() throws Exception {
        return mvc.perform(get("/api/liberacao/" + practitioner.getId()).header(SessaoInterceptor.CABECALHO, registry.getId().toString()))
                .andExpect(status().isOk());
    }

    private ResultActions pickUpKey() throws Exception {
        return mvc.perform(post("/api/liberacao/retiradas-chave")
                .header(SessaoInterceptor.CABECALHO, registry.getId().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"pessoaId\":\"" + practitioner.getId() + "\"}"));
    }

    private Pessoa person(String name, Perfil profile) {
        Pessoa person = new Pessoa();
        person.setNome(name);
        person.setPerfil(profile);
        em.persist(person);
        return person;
    }

    private Vinculo link(TipoVinculo type) {
        Vinculo link = new Vinculo();
        link.setPessoa(practitioner);
        link.setTipo(type);
        link.setSupervisor(supervisor);
        link.setDataInicio(LocalDate.of(2031, 3, 2));
        em.persist(link);
        return link;
    }

    /** Ficha do mês com uma sessão em cada data informada. */
    private void form(Vinculo link, LocalDate reference, StatusFicha status, LocalDate... sessionDates) {
        FichaMensal form = new FichaMensal();
        form.setVinculo(link);
        form.setReferencia(reference);
        form.setStatus(status);
        form.setLinhas(new ArrayList<>());
        if (sessionDates.length > 0) {
            LinhaFicha row = new LinhaFicha();
            row.setFicha(form);
            row.setUsuario(serviceUser());
            row.setModalidade(modalities.findByTipo(ModalidadeTipo.PSICOTERAPIA).orElseThrow());
            row.setSituacao(SituacaoMes.SEGUE_EM_ATENDIMENTO);
            List<SessaoFicha> sessions = new ArrayList<>();
            for (LocalDate date : sessionDates) {
                SessaoFicha session = new SessaoFicha();
                session.setLinhaFicha(row);
                session.setData(date);
                sessions.add(session);
            }
            row.setSessoes(sessions);
            form.getLinhas().add(row);
        }
        em.persist(form);
    }

    private UsuarioAtendido serviceUser() {
        UsuarioAtendido user = new UsuarioAtendido();
        user.setPessoa(person("Usuário Regras " + System.nanoTime(), null));
        user.setVinculoUFRN(VinculoUFRN.ALUNO);
        em.persist(user);
        return user;
    }

    private void exception(LocalDate validUntil) {
        ExcecaoSupervisor exception = new ExcecaoSupervisor();
        exception.setPessoa(practitioner);
        exception.setSupervisor(supervisor);
        exception.setMotivo("Pode usar as salas enquanto corrige.");
        exception.setValidaAte(validUntil);
        em.persist(exception);
    }

    private RetiradaChave keyPickup(LocalDate day) {
        RetiradaChave pickup = new RetiradaChave();
        pickup.setPessoa(practitioner);
        pickup.setRetiradaEm(day.atTime(14, 0));
        pickup.setVerificadaEm(day.atTime(14, 0));
        em.persist(pickup);
        return pickup;
    }
}
