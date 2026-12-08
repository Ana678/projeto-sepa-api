package br.ufrn.imd.sepa.seed;

import br.ufrn.imd.sepa.entity.Projeto;
import br.ufrn.imd.sepa.repository.ProjetoRepository;
import java.util.Map;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Projetos fictícios para as atividades coletivas; o booleano diz se é projeto próprio do SEPA. */
@Component
@ConditionalOnProperty(name = "sepa.seed.enabled", havingValue = "true", matchIfMissing = true)
public class SeedProjects implements ApplicationRunner {

    private static final Map<String, Boolean> PROJECTS = Map.of(
            "Projeto Acolher", true,
            "Projeto Escuta Ativa", false,
            "Saúde Mental na Escola", false);

    private final ProjetoRepository projects;

    public SeedProjects(ProjetoRepository projects) {
        this.projects = projects;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        PROJECTS.forEach((name, own) -> {
            if (projects.findByNome(name).isEmpty()) {
                Projeto project = new Projeto();
                project.setNome(name);
                project.setProprio(own);
                projects.save(project);
            }
        });
    }
}
