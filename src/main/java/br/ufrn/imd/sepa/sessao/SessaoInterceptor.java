package br.ufrn.imd.sepa.sessao;

import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.repository.PessoaRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

/** Sem login (decisão do grupo): o cabeçalho {@value #CABECALHO} identifica a pessoa escolhida na entrada, e o back decide o que cada perfil pode ver. */
@Component
public class SessaoInterceptor implements HandlerInterceptor {

    public static final String CABECALHO = "X-Pessoa-Id";
    static final String ATRIBUTO = SessaoInterceptor.class.getName() + ".pessoa";

    private final PessoaRepository pessoas;

    public SessaoInterceptor(PessoaRepository pessoas) {
        this.pessoas = pessoas;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod metodo)) {
            return true;
        }
        Pessoa pessoa = identificar(request.getHeader(CABECALHO));
        request.setAttribute(ATRIBUTO, pessoa);

        PerfisPermitidos permitidos = metodo.getMethodAnnotation(PerfisPermitidos.class);
        if (permitidos == null) {
            permitidos = metodo.getBeanType().getAnnotation(PerfisPermitidos.class);
        }
        if (permitidos != null && Arrays.stream(permitidos.value()).noneMatch(p -> p == pessoa.getPerfil())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Seu perfil não tem acesso a esta funcionalidade.");
        }
        return true;
    }

    private Pessoa identificar(String valor) {
        if (valor == null || valor.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Escolha quem você é para continuar.");
        }
        UUID id;
        try {
            id = UUID.fromString(valor.trim());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Pessoa não encontrada.");
        }
        return pessoas.findByIdAndPerfilIsNotNull(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Pessoa não encontrada."));
    }
}
