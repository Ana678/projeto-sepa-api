package br.ufrn.imd.sepa.config;

import br.ufrn.imd.sepa.enums.CategoriaAtividade;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * O Hibernate cria um CHECK com os valores de cada enum gravado como texto, mas o {@code ddl-auto=update} não o
 * atualiza quando o enum ganha um valor. Aqui o CHECK das colunas listadas é refeito com os valores atuais, antes dos
 * seeds, para o banco de quem já rodava o sistema aceitar os novos valores.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class EnumCheckConstraints implements ApplicationRunner {

    /** "tabela.coluna" -> enum gravado nela. */
    private static final Map<String, Class<? extends Enum<?>>> COLUMNS = Map.of(
            "atividade_coletiva.categoria", CategoriaAtividade.class);

    private final JdbcTemplate jdbc;

    public EnumCheckConstraints(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        COLUMNS.forEach((tableColumn, type) -> {
            String table = tableColumn.substring(0, tableColumn.indexOf('.'));
            String column = tableColumn.substring(tableColumn.indexOf('.') + 1);
            String constraint = table + "_" + column + "_check";
            String values = Arrays.stream(type.getEnumConstants())
                    .map(value -> "'" + value.name() + "'")
                    .collect(Collectors.joining(", "));
            jdbc.execute("alter table " + table + " drop constraint if exists " + constraint);
            jdbc.execute("alter table " + table + " add constraint " + constraint + " check (" + column + " in (" + values + "))");
        });
    }
}
