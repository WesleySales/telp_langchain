package br.com.restaurante.services;

import br.com.restaurante.ai.Atendente;
import br.com.restaurante.ai.AtendentesPorModelo;
import br.com.restaurante.ai.RoteadorModelos;
import br.com.restaurante.dto.ChatRespostaDTO;
import br.com.restaurante.dto.MensagemHistoricoDTO;
import br.com.restaurante.entities.Usuario;
import br.com.restaurante.exceptions.UsuarioNaoEncontradoException;
import br.com.restaurante.repository.UsuarioRepository;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.service.Result;
import dev.langchain4j.service.tool.ToolExecution;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Recebe a mensagem do cliente, escolhe o modelo pelo roteador, chama o atendente
 * e registra no log: usuário, modelo escolhido e ferramentas chamadas.
 * Também devolve o histórico legível da conversa, que a página mostra quando o usuário volta.
 */
@Service
public class AtendenteService {

    private static final Logger log = LoggerFactory.getLogger(AtendenteService.class);

    private final AtendentesPorModelo atendentes;
    private final RoteadorModelos roteador;
    private final UsuarioRepository usuarioRepository;
    private final ChatMemoryStore memoria;
    /** Uma mensagem por vez por usuário, para duas requisições simultâneas não sobrescreverem a memória. */
    private final Map<Long, Object> travas = new ConcurrentHashMap<>();

    public AtendenteService(AtendentesPorModelo atendentes, RoteadorModelos roteador,
                            UsuarioRepository usuarioRepository, ChatMemoryStore memoria) {
        this.atendentes = atendentes;
        this.roteador = roteador;
        this.usuarioRepository = usuarioRepository;
        this.memoria = memoria;
    }

    public ChatRespostaDTO conversar(Long usuarioId, String mensagem) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(usuarioId));
        RoteadorModelos.Decisao decisao = roteador.rotear(mensagem);
        Atendente atendente = atendentes.para(decisao.modelo());

        log.info(">> usuario={} ({}) modelo={} motivo=\"{}\" mensagem=\"{}\"",
                usuario.getId(), usuario.getNome(), decisao.modelo().rotulo(), decisao.motivo(), resumir(mensagem));

        long inicio = System.currentTimeMillis();
        Result<String> resultado;
        synchronized (travas.computeIfAbsent(usuarioId, id -> new Object())) {
            List<ChatMessage> historicoAntes = memoria.getMessages(usuarioId);
            try {
                resultado = atendente.conversar(usuario.getId(), usuario.getNome(), mensagem);
            } catch (RuntimeException e) {
                // O LangChain4j grava a pergunta na memória antes de chamar o modelo. Se o modelo falhar
                // (fora do ar, timeout), desfazemos para não deixar perguntas sem resposta no histórico.
                // Pedidos já gravados por alguma ferramenta continuam no banco e aparecem em meusPedidos.
                memoria.updateMessages(usuarioId, historicoAntes);
                log.warn("<< usuario={} modelo={} FALHOU: {}", usuario.getId(), decisao.modelo().rotulo(), e.toString());
                throw e;
            }
        }

        List<String> ferramentas = resultado.toolExecutions() == null ? List.of()
                : resultado.toolExecutions().stream().map(ToolExecution::request).map(r -> r.name()).toList();

        log.info("<< usuario={} modelo={} ferramentas={} tempo={}ms",
                usuario.getId(), decisao.modelo().rotulo(), ferramentas, System.currentTimeMillis() - inicio);
        if (resultado.toolExecutions() != null) {
            resultado.toolExecutions().forEach(t ->
                    log.info("   tool {} args={} -> {}", t.request().name(), t.request().arguments(), resumir(t.result())));
        }

        return new ChatRespostaDTO(resultado.content(), decisao.modelo().rotulo(), ferramentas);
    }

    public List<MensagemHistoricoDTO> historico(Long usuarioId) {
        if (!usuarioRepository.existsById(usuarioId)) {
            throw new UsuarioNaoEncontradoException(usuarioId);
        }
        List<MensagemHistoricoDTO> mensagens = new ArrayList<>();
        for (ChatMessage mensagem : memoria.getMessages(usuarioId)) {
            if (mensagem instanceof UserMessage usuario && usuario.hasSingleText()) {
                mensagens.add(new MensagemHistoricoDTO("cliente", usuario.singleText()));
            } else if (mensagem instanceof AiMessage ia && ia.text() != null && !ia.text().isBlank()) {
                mensagens.add(new MensagemHistoricoDTO("atendente", ia.text()));
            }
            // Mensagens de sistema e resultados de ferramentas ficam de fora.
        }
        return mensagens;
    }

    private static String resumir(String texto) {
        if (texto == null) {
            return "";
        }
        String linha = texto.replaceAll("\\s+", " ").strip();
        return linha.length() > 120 ? linha.substring(0, 117) + "..." : linha;
    }
}
