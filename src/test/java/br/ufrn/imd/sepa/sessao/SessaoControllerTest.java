package br.ufrn.imd.sepa.sessao;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.repository.PessoaRepository;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class SessaoControllerTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    PessoaRepository pessoas;

    Pessoa atendido;
    Pessoa atuante;
    Pessoa registro;

    @BeforeEach
    void criarPessoas() {
        atendido = salvar("Atendido Teste " + UUID.randomUUID(), null);
        atuante = salvar("Atuante Teste", Perfil.ATUANTE);
        registro = salvar("Registro Teste", Perfil.REGISTRO);
    }

    @AfterEach
    void apagarPessoas() {
        pessoas.deleteAll(java.util.List.of(atendido, atuante, registro));
    }

    @Test
    void listaSoQuemTemPerfilESemDadosPessoais() throws Exception {
        mvc.perform(get("/api/sessao/pessoas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].nome", hasItem("Atuante Teste")))
                .andExpect(jsonPath("$[*].nome", not(hasItem(atendido.getNome()))))
                .andExpect(jsonPath("$[*].perfil", not(hasItem((Object) null))))
                .andExpect(jsonPath("$[0].cpf").doesNotExist())
                .andExpect(jsonPath("$[0].criadoEm").doesNotExist());
    }

    @Test
    void devolveAPessoaEscolhida() throws Exception {
        mvc.perform(get("/api/sessao").header(SessaoInterceptor.CABECALHO, atuante.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(atuante.getId().toString()))
                .andExpect(jsonPath("$.perfil").value("ATUANTE"));
    }

    @Test
    void semCabecalhoRecusa() throws Exception {
        mvc.perform(get("/api/sessao"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").exists());
    }

    @Test
    void idInvalidoOuDesconhecidoRecusa() throws Exception {
        mvc.perform(get("/api/sessao").header(SessaoInterceptor.CABECALHO, "nao-e-uuid"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/sessao").header(SessaoInterceptor.CABECALHO, UUID.randomUUID().toString()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void pessoaSemPerfilNaoEntra() throws Exception {
        mvc.perform(get("/api/sessao").header(SessaoInterceptor.CABECALHO, atendido.getId().toString()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void perfilSemPermissaoRecebe403() throws Exception {
        mvc.perform(get("/api/teste/so-registro").header(SessaoInterceptor.CABECALHO, atuante.getId().toString()))
                .andExpect(status().isForbidden());
    }

    @Test
    void perfilPermitidoPassa() throws Exception {
        mvc.perform(get("/api/teste/so-registro").header(SessaoInterceptor.CABECALHO, registro.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string("Registro Teste"));
    }

    private Pessoa salvar(String nome, Perfil perfil) {
        Pessoa p = new Pessoa();
        p.setNome(nome);
        p.setPerfil(perfil);
        return pessoas.save(p);
    }
}
