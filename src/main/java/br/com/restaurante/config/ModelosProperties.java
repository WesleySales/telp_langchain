package br.com.restaurante.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuração dos dois modelos, lida de {@code modelos.*} no application.yml
 * (que por sua vez lê variáveis de ambiente). Nenhuma chave fica no código.
 */
@ConfigurationProperties(prefix = "modelos")
public record ModelosProperties(Modelo rapido, Modelo forte, Integer timeoutSegundos, Boolean logRequisicoes) {

    public ModelosProperties {
        if (timeoutSegundos == null || timeoutSegundos <= 0) {
            timeoutSegundos = 120;
        }
        if (logRequisicoes == null) {
            logRequisicoes = false;
        }
    }

    /** Qualquer provedor com API compatível com OpenAI: OpenAI, Gemini, Ollama etc. */
    public record Modelo(String baseUrl, String apiKey, String nome, Double temperatura) {
    }
}
