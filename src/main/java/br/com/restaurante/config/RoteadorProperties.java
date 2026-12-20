package br.com.restaurante.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/** Regras do roteador de modelos, lidas de {@code roteador.*} no application.yml. */
@ConfigurationProperties(prefix = "roteador")
public record RoteadorProperties(int tamanhoMaximoSimples, List<String> palavrasChaveComplexas) {

    public RoteadorProperties {
        if (tamanhoMaximoSimples <= 0) {
            tamanhoMaximoSimples = 200;
        }
        palavrasChaveComplexas = palavrasChaveComplexas == null ? List.of() : List.copyOf(palavrasChaveComplexas);
    }
}
