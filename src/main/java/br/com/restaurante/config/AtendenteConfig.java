package br.com.restaurante.config;

import br.com.restaurante.repository.JpaChatMemoryStore;
import br.com.restaurante.services.Atendente;
import br.com.restaurante.services.RestauranteTools;
import br.com.restaurante.services.Atendentes;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.tool.ToolArgumentsErrorHandler;
import dev.langchain4j.service.tool.ToolExecutionErrorHandler;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Monta as duas instâncias do {@link Atendente}. Elas diferem só no modelo:
 * as ferramentas e o {@link ChatMemoryProvider} são os mesmos objetos, então
 * uma conversa iniciada no modelo rápido continua no forte com o mesmo histórico.
 */
@Configuration
public class AtendenteConfig {

    @Bean
    public ChatMemoryProvider chatMemoryProvider(JpaChatMemoryStore store,
                                                 @Value("${atendente.janela-memoria:20}") int janela) {
        return usuarioId -> MessageWindowChatMemory.builder()
                .id(usuarioId)
                .maxMessages(janela)
                .chatMemoryStore(store)
                .build();
    }

    @Bean
    public Atendentes atendentes(@Qualifier("modeloRapido") ChatModel modeloRapido,
                                                 @Qualifier("modeloForte") ChatModel modeloForte,
                                                 RestauranteTools tools,
                                                 ChatMemoryProvider memoria) {
        return new Atendentes(
                criar(modeloRapido, tools, memoria),
                criar(modeloForte, tools, memoria));
    }

    public static Atendente criar(ChatModel modelo, RestauranteTools tools, ChatMemoryProvider memoria) {
        return AiServices.builder(Atendente.class)
                .chatModel(modelo)
                .tools(tools)
                .chatMemoryProvider(memoria)
                // Argumentos inválidos gerados pelo modelo: ele recebe o erro e pode tentar de novo.
                .toolArgumentsErrorHandler(ToolArgumentsErrorHandler.sendExceptionMessageToLlm())
                // Exceções inesperadas não vão para o modelo (não vazam detalhes internos);
                // erros de negócio já voltam como texto pelas próprias ferramentas.
                .toolExecutionErrorHandler(ToolExecutionErrorHandler.failInvocationUnlessVisibleToLlm())
                .build();
    }
}
