package br.com.restaurante.repository;

import br.com.restaurante.entities.Conversa;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ChatMessageDeserializer;
import dev.langchain4j.data.message.ChatMessageSerializer;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Memória conversacional persistente: guarda o histórico de cada usuário na tabela {@code conversa}.
 * A chave da memória (memoryId) é o id do usuário, então o histórico sobrevive a novas sessões
 * e a reinícios da aplicação, e é o mesmo para o modelo rápido e para o forte.
 */
@Component
public class JpaChatMemoryStore implements ChatMemoryStore {

    private final ConversaRepository conversaRepository;
    private final UsuarioRepository usuarioRepository;

    public JpaChatMemoryStore(ConversaRepository conversaRepository, UsuarioRepository usuarioRepository) {
        this.conversaRepository = conversaRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChatMessage> getMessages(Object memoryId) {
        return conversaRepository.findByUsuarioId(paraUsuarioId(memoryId))
                .map(conversa -> ChatMessageDeserializer.messagesFromJson(conversa.getMensagensJson()))
                .map(mensagens -> (List<ChatMessage>) new ArrayList<>(mensagens))
                .orElseGet(ArrayList::new);
    }

    @Override
    @Transactional
    public void updateMessages(Object memoryId, List<ChatMessage> messages) {
        Long usuarioId = paraUsuarioId(memoryId);
        String json = ChatMessageSerializer.messagesToJson(messages);
        Conversa conversa = conversaRepository.findByUsuarioId(usuarioId)
                .orElseGet(() -> new Conversa(
                        usuarioRepository.findById(usuarioId).orElseThrow(() ->
                                new IllegalArgumentException("Usuário não encontrado: " + usuarioId)),
                        json));
        conversa.setMensagensJson(json);
        conversaRepository.save(conversa);
    }

    @Override
    @Transactional
    public void deleteMessages(Object memoryId) {
        conversaRepository.deleteByUsuarioId(paraUsuarioId(memoryId));
    }

    private static Long paraUsuarioId(Object memoryId) {
        if (memoryId instanceof Long id) {
            return id;
        }
        if (memoryId instanceof Number numero) {
            return numero.longValue();
        }
        return Long.valueOf(String.valueOf(memoryId));
    }
}
