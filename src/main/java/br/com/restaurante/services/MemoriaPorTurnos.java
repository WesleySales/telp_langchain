package br.com.restaurante.services;

import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;

import java.util.ArrayList;
import java.util.List;

/**
 * Janela de memória que guarda as últimas {@code maxMensagens} mensagens, cortando sempre por
 * <b>turnos inteiros</b>: depois da mensagem de sistema, o histórico começa numa mensagem do cliente.
 * <p>
 * O {@code MessageWindowChatMemory} padrão corta mensagem a mensagem. Com muitas chamadas de ferramenta,
 * o histórico pode passar a começar numa chamada de ferramenta "órfã", e o Gemini recusa com
 * "function call turn comes immediately after a user turn". O turno em andamento (a partir da última
 * mensagem do cliente) nunca é cortado, para não perder a pergunta atual.
 * <p>
 * O estado fica todo no {@link ChatMemoryStore}: cada leitura e escrita vai ao banco, então a mesma
 * memória serve aos dois modelos e sobrevive a reinícios.
 */
public class MemoriaPorTurnos implements ChatMemory {

    private final Object id;
    private final int maxMensagens;
    private final ChatMemoryStore store;

    public MemoriaPorTurnos(Object id, int maxMensagens, ChatMemoryStore store) {
        if (maxMensagens < 2) {
            throw new IllegalArgumentException("maxMensagens deve ser pelo menos 2");
        }
        this.id = id;
        this.maxMensagens = maxMensagens;
        this.store = store;
    }

    @Override
    public Object id() {
        return id;
    }

    @Override
    public void add(ChatMessage mensagem) {
        List<ChatMessage> mensagens = new ArrayList<>(store.getMessages(id));
        if (mensagem instanceof SystemMessage) {
            // Só uma mensagem de sistema, sempre no início; se mudou (ex.: nome do cliente), substitui.
            mensagens.removeIf(m -> m instanceof SystemMessage);
            mensagens.addFirst(mensagem);
        } else {
            mensagens.add(mensagem);
        }
        store.updateMessages(id, cortar(mensagens, maxMensagens));
    }

    @Override
    public List<ChatMessage> messages() {
        return cortar(new ArrayList<>(store.getMessages(id)), maxMensagens);
    }

    @Override
    public void clear() {
        store.deleteMessages(id);
    }

    /** Remove turnos antigos até caber na janela, mantendo a mensagem de sistema e o turno atual. */
    static List<ChatMessage> cortar(List<ChatMessage> mensagens, int maxMensagens) {
        SystemMessage sistema = mensagens.stream()
                .filter(SystemMessage.class::isInstance).map(SystemMessage.class::cast)
                .findFirst().orElse(null);
        List<ChatMessage> conversa = new ArrayList<>(mensagens.stream()
                .filter(m -> !(m instanceof SystemMessage)).toList());

        int limite = sistema == null ? maxMensagens : maxMensagens - 1;
        int inicioTurnoAtual = ultimoIndiceDeCliente(conversa);

        // Descarta turnos inteiros do começo enquanto passar do limite (sem tocar no turno atual).
        while (conversa.size() > limite && inicioTurnoAtual > 0) {
            int proximoTurno = proximoIndiceDeCliente(conversa, 1);
            if (proximoTurno < 0 || proximoTurno > inicioTurnoAtual) {
                break;
            }
            conversa.subList(0, proximoTurno).clear();
            inicioTurnoAtual -= proximoTurno;
        }
        // Garante que o histórico comece numa mensagem do cliente (corrige dados antigos já cortados ao meio).
        int primeiro = proximoIndiceDeCliente(conversa, 0);
        if (primeiro > 0) {
            conversa.subList(0, primeiro).clear();
        }

        List<ChatMessage> resultado = new ArrayList<>();
        if (sistema != null) {
            resultado.add(sistema);
        }
        resultado.addAll(conversa);
        return resultado;
    }

    private static int ultimoIndiceDeCliente(List<ChatMessage> conversa) {
        for (int i = conversa.size() - 1; i >= 0; i--) {
            if (conversa.get(i) instanceof UserMessage) {
                return i;
            }
        }
        return -1;
    }

    private static int proximoIndiceDeCliente(List<ChatMessage> conversa, int aPartirDe) {
        for (int i = aPartirDe; i < conversa.size(); i++) {
            if (conversa.get(i) instanceof UserMessage) {
                return i;
            }
        }
        return -1;
    }
}
