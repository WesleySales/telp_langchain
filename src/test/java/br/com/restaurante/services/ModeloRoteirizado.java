package br.com.restaurante.services;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/**
 * Modelo falso para testes: em vez de chamar um LLM, segue um roteiro.
 * Pode pedir a execução de uma ferramenta e, depois de receber o resultado, responde
 * com um texto que inclui esse resultado. Guarda todas as requisições recebidas.
 */
class ModeloRoteirizado implements ChatModel {

    private final String rotulo;
    private final Deque<ToolExecutionRequest> ferramentasAChamar = new ArrayDeque<>();
    final List<ChatRequest> requisicoes = new ArrayList<>();
    private boolean falhar;

    ModeloRoteirizado(String rotulo) {
        this.rotulo = rotulo;
    }

    /** Na próxima mensagem do usuário, o modelo pedirá esta ferramenta. */
    ModeloRoteirizado chamar(String ferramenta, String argumentosJson) {
        ferramentasAChamar.add(ToolExecutionRequest.builder()
                .id(UUID.randomUUID().toString())
                .name(ferramenta)
                .arguments(argumentosJson)
                .build());
        return this;
    }

    /** Simula o provedor fora do ar na próxima chamada. */
    void falharNaProxima() {
        falhar = true;
    }

    @Override
    public ChatResponse doChat(ChatRequest request) {
        requisicoes.add(request);
        if (falhar) {
            falhar = false;
            throw new RuntimeException("Connection refused");
        }
        ChatMessage ultima = request.messages().getLast();

        AiMessage resposta;
        if (ultima instanceof ToolExecutionResultMessage resultado) {
            resposta = AiMessage.from("[" + rotulo + "] " + resultado.text());
        } else if (!ferramentasAChamar.isEmpty()) {
            resposta = AiMessage.from(ferramentasAChamar.poll());
        } else {
            resposta = AiMessage.from("[" + rotulo + "] resposta sem ferramenta");
        }
        return ChatResponse.builder().aiMessage(resposta).build();
    }

    /** Todo o texto que o modelo recebeu na última requisição (histórico incluso). */
    String textoDaUltimaRequisicao() {
        return requisicoes.getLast().messages().toString();
    }
}
