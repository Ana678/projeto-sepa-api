package br.ufrn.imd.sepa.sessao;

import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.enums.Perfil;
import java.util.UUID;

/** Sem CPF nem outros dados pessoais. */
public record PessoaResumo(UUID id, String nome, Perfil perfil) {

    public static PessoaResumo de(Pessoa pessoa) {
        return new PessoaResumo(pessoa.getId(), pessoa.getNome(), pessoa.getPerfil());
    }
}
