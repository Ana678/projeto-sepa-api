package br.ufrn.imd.sepa.seed;

import static org.assertj.core.api.Assertions.assertThat;

import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.repository.PessoaRepository;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class SeedPessoasTest {

    @Autowired
    SeedPessoas seed;

    @Autowired
    PessoaRepository pessoas;

    @Test
    void temGenteDeTodosOsPerfisERodarDeNovoNaoDuplica() {
        int antes = pessoas.findByPerfilIsNotNullOrderByPerfilAscNomeAsc().size();
        seed.run(new DefaultApplicationArguments());

        var lista = pessoas.findByPerfilIsNotNullOrderByPerfilAscNomeAsc();
        assertThat(lista).hasSize(antes);
        assertThat(lista).extracting(Pessoa::getPerfil).containsAll(Arrays.asList(Perfil.values()));
    }
}
