package br.ufrn.imd.sepa.seed;

import br.ufrn.imd.sepa.entity.HistoricoNadaConsta;
import br.ufrn.imd.sepa.entity.HistoricoVinculoNadaConsta;
import br.ufrn.imd.sepa.entity.PendenciaNadaConsta;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.Vinculo;
import br.ufrn.imd.sepa.enums.OrigemPendencia;
import br.ufrn.imd.sepa.enums.StatusPendencia;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import br.ufrn.imd.sepa.repository.HistoricoNadaConstaRepository;
import br.ufrn.imd.sepa.repository.PessoaRepository;
import br.ufrn.imd.sepa.repository.VinculoRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Histórico de 2025 para o Nada Consta, como viria das planilhas anuais ("Situação dos alunos para nada consta").
 * Roda depois das pessoas e só se ainda não houver histórico algum.
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
@ConditionalOnProperty(name = "sepa.seed.enabled", havingValue = "true", matchIfMissing = true)
public class SeedNadaConsta implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedNadaConsta.class);
    private static final LocalDate START_2025 = LocalDate.of(2025, 3, 3);
    private static final LocalDate END_2025 = LocalDate.of(2025, 12, 19);

    private final PessoaRepository people;
    private final VinculoRepository links;
    private final HistoricoNadaConstaRepository histories;

    public SeedNadaConsta(PessoaRepository people, VinculoRepository links, HistoricoNadaConstaRepository histories) {
        this.people = people;
        this.links = links;
        this.histories = histories;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (histories.count() > 0) {
            return;
        }
        Optional<Pessoa> helena = person("Profa. Helena Duarte");

        // 2025 resolvido: sem pendência e já incluído no SIPAC
        person("Beatriz Lima").ifPresent(beatriz -> {
            Vinculo link = link2025(beatriz, TipoVinculo.QUARTO_ANO, helena.orElse(null), null);
            history(beatriz, link, true);
        });

        // 2025 com pendência da planilha e do SigSaúde
        person("Lucas Andrade").ifPresent(lucas -> {
            Vinculo link = link2025(lucas, TipoVinculo.EXTENSAO, helena.orElse(null), "Projeto Escuta Ativa");
            HistoricoVinculoNadaConsta historyLink = history(lucas, link, false);
            pendency(historyLink, OrigemPendencia.FICHA, "Ficha de outubro de 2025 não entregue (planilha de 2025)",
                    LocalDate.of(2025, 10, 1));
            pendency(historyLink, OrigemPendencia.SIGSAUDE,
                    "Prontuário não finalizado no SigSaúde: atendimento de 12/06/2025 (Psicoterapia)", null);
            histories.save(historyLink.getHistorico());
        });

        log.info("Seed: histórico de 2025 do Nada Consta ({} registros)", histories.count());
    }

    private Optional<Pessoa> person(String name) {
        return people.findAll().stream().filter(person -> name.equals(person.getNome())).findFirst();
    }

    /** O vínculo de 2025, se ainda não existir (seed antigo não tinha). */
    private Vinculo link2025(Pessoa person, TipoVinculo type, Pessoa supervisor, String project) {
        return links.findByPessoaIdOrderByDataInicioAsc(person.getId()).stream()
                .filter(link -> link.getDataInicio().getYear() == 2025 && link.getTipo() == type)
                .findFirst()
                .orElseGet(() -> {
                    Vinculo link = new Vinculo();
                    link.setPessoa(person);
                    link.setTipo(type);
                    link.setSupervisor(supervisor);
                    link.setProjeto(project);
                    link.setDataInicio(START_2025);
                    link.setDataFim(END_2025);
                    return links.save(link);
                });
    }

    private HistoricoVinculoNadaConsta history(Pessoa person, Vinculo link, boolean insertedInSipac) {
        HistoricoNadaConsta history = new HistoricoNadaConsta();
        history.setPessoa(person);
        history.setAno(2025);
        history.setInseridoSipac(insertedInSipac);
        HistoricoVinculoNadaConsta historyLink = new HistoricoVinculoNadaConsta();
        historyLink.setHistorico(history);
        historyLink.setVinculo(link);
        historyLink.setPendencias(new ArrayList<>());
        history.setVinculos(new ArrayList<>(List.of(historyLink)));
        histories.save(history);
        return historyLink;
    }

    private static void pendency(HistoricoVinculoNadaConsta historyLink, OrigemPendencia origin, String description,
            LocalDate formReference) {
        PendenciaNadaConsta pendency = new PendenciaNadaConsta();
        pendency.setHistoricoVinculo(historyLink);
        pendency.setOrigem(origin);
        pendency.setDescricao(description);
        pendency.setReferenciaFicha(formReference);
        pendency.setStatus(StatusPendencia.ABERTA);
        historyLink.getPendencias().add(pendency);
    }
}
