package br.ufrn.imd.sepa.sessao;

import java.util.List;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class SessaoWebConfig implements WebMvcConfigurer {

    private final SessaoInterceptor interceptor;
    private final PessoaAtualResolver resolver;

    public SessaoWebConfig(SessaoInterceptor interceptor, PessoaAtualResolver resolver) {
        this.interceptor = interceptor;
        this.resolver = resolver;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // a lista de pessoas é o que se vê antes de escolher, por isso fica de fora
        registry.addInterceptor(interceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns("/api/sessao/pessoas");
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(resolver);
    }
}
