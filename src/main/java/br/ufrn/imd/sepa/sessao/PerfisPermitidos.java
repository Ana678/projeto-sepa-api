package br.ufrn.imd.sepa.sessao;

import br.ufrn.imd.sepa.enums.Perfil;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Perfis que podem chamar o endpoint (no método ou na classe). Sem a anotação, qualquer pessoa selecionada pode. */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface PerfisPermitidos {
    Perfil[] value();
}
