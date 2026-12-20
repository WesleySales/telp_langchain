package br.com.restaurante.config;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.googleai.GeminiThinkingConfig;
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Cria os dois modelos (rápido e forte). Cada um escolhe seu provedor:
 * <ul>
 *   <li>{@code gemini}: módulo nativo do Google Gemini no LangChain4j. Preserva as "thought signatures",
 *       que os modelos Gemini 3+ exigem de volta para chamar ferramentas;</li>
 *   <li>{@code openai}: módulo OpenAI, para qualquer API compatível (OpenAI, Ollama...).</li>
 * </ul>
 */
@Configuration
public class ModelosConfig {

    private static final Logger log = LoggerFactory.getLogger(ModelosConfig.class);

    @Bean
    public ChatModel modeloRapido(ModelosProperties props) {
        return criar("rapido", props.rapido(), props);
    }

    @Bean
    public ChatModel modeloForte(ModelosProperties props) {
        return criar("forte", props.forte(), props);
    }

    private static ChatModel criar(String rotulo, ModelosProperties.Modelo modelo, ModelosProperties props) {
        if (modelo == null || vazio(modelo.nome())) {
            throw new IllegalStateException("Configure modelos." + rotulo + ".nome");
        }
        String provedor = vazio(modelo.provedor()) ? "gemini" : modelo.provedor().strip().toLowerCase();
        log.info("Modelo {}: {} (provedor {}{}{})", rotulo, modelo.nome(), provedor,
                vazio(modelo.pensamento()) ? "" : ", pensamento " + modelo.pensamento(),
                vazio(modelo.baseUrl()) ? "" : ", " + modelo.baseUrl());

        return switch (provedor) {
            case "gemini" -> gemini(rotulo, modelo, props);
            case "openai" -> openAi(rotulo, modelo, props);
            default -> throw new IllegalStateException(
                    "Provedor desconhecido em modelos." + rotulo + ".provedor: '" + provedor + "' (use gemini ou openai)");
        };
    }

    private static ChatModel gemini(String rotulo, ModelosProperties.Modelo modelo, ModelosProperties props) {
        avisarSeSemChave(rotulo, modelo);
        var builder = GoogleAiGeminiChatModel.builder()
                .apiKey(vazio(modelo.apiKey()) ? "sem-chave" : modelo.apiKey())
                .modelName(modelo.nome())
                .temperature(modelo.temperatura())
                .timeout(Duration.ofSeconds(props.timeoutSegundos()))
                // Recebe e reenvia o "pensamento" e as assinaturas: sem isso o Gemini 3+ recusa
                // a segunda volta de uma chamada de ferramenta (erro "missing a thought_signature").
                .returnThinking(true)
                .sendThinking(true)
                .logRequests(props.logRequisicoes())
                .logResponses(props.logRequisicoes());
        if (!vazio(modelo.pensamento())) {
            builder.thinkingConfig(GeminiThinkingConfig.builder()
                    .thinkingLevel(modelo.pensamento().strip().toLowerCase())
                    .includeThoughts(true)
                    .build());
        }
        if (!vazio(modelo.baseUrl())) {
            builder.baseUrl(modelo.baseUrl());
        }
        return builder.build();
    }

    private static ChatModel openAi(String rotulo, ModelosProperties.Modelo modelo, ModelosProperties props) {
        if (vazio(modelo.baseUrl())) {
            throw new IllegalStateException("Com provedor openai, configure modelos." + rotulo + ".base-url");
        }
        boolean local = modelo.baseUrl().contains("localhost") || modelo.baseUrl().contains("127.0.0.1");
        if (!local) {
            avisarSeSemChave(rotulo, modelo);
        }
        return OpenAiChatModel.builder()
                .baseUrl(modelo.baseUrl())
                .apiKey(vazio(modelo.apiKey()) ? "sem-chave" : modelo.apiKey())
                .modelName(modelo.nome())
                .temperature(modelo.temperatura())
                .timeout(Duration.ofSeconds(props.timeoutSegundos()))
                .logRequests(props.logRequisicoes())
                .logResponses(props.logRequisicoes())
                .build();
    }

    private static void avisarSeSemChave(String rotulo, ModelosProperties.Modelo modelo) {
        if (vazio(modelo.apiKey())) {
            log.warn("Modelo {} sem chave de API! Crie o arquivo .env na raiz do projeto com GEMINI_API_KEY=sua_chave "
                    + "(veja .env.example). Sem a chave, o chat vai responder 'atendente indisponível'.", rotulo);
        }
    }

    private static boolean vazio(String texto) {
        return texto == null || texto.isBlank();
    }
}
