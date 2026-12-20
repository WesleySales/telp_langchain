package br.com.restaurante.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Documentação Swagger em /swagger-ui.html (JSON em /v3/api-docs). */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI().info(new Info()
                .title("Atendente Virtual de Restaurante")
                .version("1.0")
                .description("""
                        Atendente de restaurante com LangChain4j: chamada de ferramentas, \
                        roteamento entre modelo rápido e forte, e memória persistente por usuário.
                        Fluxo: 1) POST /usuarios para obter o id; 2) POST /chat com usuarioId e mensagem."""));
    }
}
