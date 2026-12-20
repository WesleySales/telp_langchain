package br.com.restaurante.config;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/** Cria os dois modelos (rápido e forte) usando o módulo OpenAI do LangChain4j. */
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
        if (modelo == null || modelo.nome() == null || modelo.baseUrl() == null) {
            throw new IllegalStateException("Configure modelos." + rotulo + ".base-url e modelos." + rotulo + ".nome");
        }
        log.info("Modelo {}: {} em {}", rotulo, modelo.nome(), modelo.baseUrl());
        boolean semChave = modelo.apiKey() == null || modelo.apiKey().isBlank();
        boolean local = modelo.baseUrl().contains("localhost") || modelo.baseUrl().contains("127.0.0.1");
        if (semChave && !local) {
            log.warn("Modelo {} sem chave de API! Crie o arquivo .env na raiz do projeto com GEMINI_API_KEY=sua_chave "
                    + "(veja .env.example). Sem a chave, o chat vai responder 'atendente indisponível'.", rotulo);
        }
        return OpenAiChatModel.builder()
                .baseUrl(modelo.baseUrl())
                .apiKey(semChave ? "sem-chave" : modelo.apiKey())
                .modelName(modelo.nome())
                .temperature(modelo.temperatura())
                .timeout(Duration.ofSeconds(props.timeoutSegundos()))
                .logRequests(props.logRequisicoes())
                .logResponses(props.logRequisicoes())
                .build();
    }
}
