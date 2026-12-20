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

    /**
     * @param provedor    {@code gemini} (módulo nativo do Google) ou {@code openai} (qualquer API compatível: OpenAI, Ollama...)
     * @param baseUrl     obrigatório para {@code openai}; opcional para {@code gemini}
     * @param temperatura opcional; vazio usa o padrão do modelo (recomendado no Gemini 3+)
     * @param pensamento  só Gemini: nível de "pensamento" (minimal, low, medium, high); vazio usa o padrão do modelo.
     *                    Níveis altos deixam as respostas bem mais lentas.
     */
    public record Modelo(String provedor, String baseUrl, String apiKey, String nome, Double temperatura,
                         String pensamento) {
    }
}
