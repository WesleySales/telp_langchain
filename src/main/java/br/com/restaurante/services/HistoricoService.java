package br.com.restaurante.services;

import br.com.restaurante.dto.MensagemHistoricoDTO;
import br.com.restaurante.repository.JpaChatMemoryStore;
import br.com.restaurante.repository.UsuarioRepository;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/** Histórico legível da conversa, para a página mostrar o que já foi dito quando o usuário volta. */
@Service
public class HistoricoService {

    private final JpaChatMemoryStore store;
    private final UsuarioRepository usuarioRepository;

    public HistoricoService(JpaChatMemoryStore store, UsuarioRepository usuarioRepository) {
        this.store = store;
        this.usuarioRepository = usuarioRepository;
    }

    public List<MensagemHistoricoDTO> historico(Long usuarioId) {
        if (!usuarioRepository.existsById(usuarioId)) {
            throw new UsuarioNaoEncontradoException(usuarioId);
        }
        List<MensagemHistoricoDTO> mensagens = new ArrayList<>();
        for (ChatMessage mensagem : store.getMessages(usuarioId)) {
            if (mensagem instanceof UserMessage usuario && usuario.hasSingleText()) {
                mensagens.add(new MensagemHistoricoDTO("cliente", usuario.singleText()));
            } else if (mensagem instanceof AiMessage ia && ia.text() != null && !ia.text().isBlank()) {
                mensagens.add(new MensagemHistoricoDTO("atendente", ia.text()));
            }
            // Mensagens de sistema e resultados de ferramentas ficam de fora.
        }
        return mensagens;
    }
}
