package br.ufrn.imd.sepa.seed;

import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.Vinculo;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import br.ufrn.imd.sepa.repository.PessoaRepository;
import br.ufrn.imd.sepa.repository.VinculoRepository;
import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Só roda se não houver ninguém com perfil no banco, então pode reiniciar a aplicação à vontade. */
@Component
@ConditionalOnProperty(name = "sepa.seed.enabled", havingValue = "true", matchIfMissing = true)
public class SeedPessoas implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedPessoas.class);
    private static final LocalDate INICIO_DO_ANO = LocalDate.of(2026, 3, 2);

    private final PessoaRepository pessoas;
    private final VinculoRepository vinculos;

    public SeedPessoas(PessoaRepository pessoas, VinculoRepository vinculos) {
        this.pessoas = pessoas;
        this.vinculos = vinculos;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!pessoas.findByPerfilIsNotNullOrderByPerfilAscNomeAsc().isEmpty()) {
            return;
        }

        Pessoa anaKarina = pessoa("Profa. Ana Karina", Perfil.SUPERVISOR);
        Pessoa rodolpho = pessoa("Prof. Rodolpho", Perfil.SUPERVISOR);

        vinculo(pessoa("Beatriz Lima", Perfil.ATUANTE), TipoVinculo.QUINTO_ANO, anaKarina, null);
        vinculo(pessoa("Isabela Freire", Perfil.ATUANTE), TipoVinculo.EXTENSAO, rodolpho, "Projeto Acolher");

        // vínculo encerrado no ano passado: some da escolha, mas continua dando nome às fichas antigas
        Pessoa lucas = pessoa("Lucas Andrade", Perfil.ATUANTE);
        vinculo(lucas, TipoVinculo.EXTENSAO, anaKarina, "Projeto Escuta Ativa", LocalDate.of(2025, 3, 3), LocalDate.of(2025, 12, 19));
        vinculo(lucas, TipoVinculo.QUARTO_ANO, rodolpho, null);

        // duplo vínculo: estágio e extensão, cada um com seu supervisor e sua ficha
        Pessoa livia = pessoa("Lívia Torres", Perfil.ATUANTE);
        vinculo(livia, TipoVinculo.QUARTO_ANO, anaKarina, null);
        vinculo(livia, TipoVinculo.EXTENSAO, rodolpho, "Projeto Acolher");

        pessoa("Maria Helena", Perfil.REGISTRO);
        pessoa("Livramento", Perfil.RECEPCAO);
        pessoa("Profa. Cynara", Perfil.GESTAO);

        log.info("Seed: {} pessoas pré-cadastradas", pessoas.findByPerfilIsNotNullOrderByPerfilAscNomeAsc().size());
    }

    private Pessoa pessoa(String nome, Perfil perfil) {
        Pessoa p = new Pessoa();
        p.setNome(nome);
        p.setPerfil(perfil);
        return pessoas.save(p);
    }

    private void vinculo(Pessoa atuante, TipoVinculo tipo, Pessoa supervisor, String projeto) {
        vinculo(atuante, tipo, supervisor, projeto, INICIO_DO_ANO, null);
    }

    private void vinculo(Pessoa atuante, TipoVinculo tipo, Pessoa supervisor, String projeto, LocalDate inicio, LocalDate fim) {
        Vinculo v = new Vinculo();
        v.setPessoa(atuante);
        v.setTipo(tipo);
        v.setSupervisor(supervisor);
        v.setProjeto(projeto);
        v.setDataInicio(inicio);
        v.setDataFim(fim);
        vinculos.save(v);
    }
}
