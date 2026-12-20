package br.com.restaurante.repository;

import br.com.restaurante.entities.Usuario;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Import(JpaChatMemoryStore.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED) // cada operação do store em sua própria transação, como em produção
class JpaChatMemoryStoreTest {

    @Autowired
    JpaChatMemoryStore store;
    @Autowired
    UsuarioRepository usuarioRepository;
    @Autowired
    ConversaRepository conversaRepository;

    Long usuarioA;
    Long usuarioB;

    @BeforeEach
    void setUp() {
        conversaRepository.deleteAll();
        usuarioRepository.deleteAll();
        usuarioA = usuarioRepository.save(new Usuario("Ana", "71999990001")).getId();
        usuarioB = usuarioRepository.save(new Usuario("Bruno", "71999990002")).getId();
    }

    @Test
    void usuarioSemConversaComecaComHistoricoVazio() {
        assertThat(store.getMessages(usuarioA)).isEmpty();
    }

    @Test
    void gravaERecuperaMensagensDoUsuario() {
        List<ChatMessage> mensagens = List.of(
                SystemMessage.from("Você é um atendente."),
                UserMessage.from("Quero uma moqueca"),
                AiMessage.from("Anotado! Qual o CEP?"));

        store.updateMessages(usuarioA, mensagens);

        assertThat(store.getMessages(usuarioA)).containsExactlyElementsOf(mensagens);
        assertThat(conversaRepository.findByUsuarioId(usuarioA)).isPresent();
    }

    @Test
    void atualizarSobrescreveAConversaSemCriarOutraLinha() {
        store.updateMessages(usuarioA, List.of(UserMessage.from("oi")));
        store.updateMessages(usuarioA, List.of(UserMessage.from("oi"), AiMessage.from("Olá!")));

        assertThat(store.getMessages(usuarioA)).hasSize(2);
        assertThat(conversaRepository.count()).isEqualTo(1);
    }

    @Test
    void usuariosTemHistoricosIsolados() {
        store.updateMessages(usuarioA, List.of(UserMessage.from("Pedido do A: 2 acarajés")));
        store.updateMessages(usuarioB, List.of(UserMessage.from("Mensagem do B")));

        assertThat(store.getMessages(usuarioA))
                .containsExactly(UserMessage.from("Pedido do A: 2 acarajés"));
        assertThat(store.getMessages(usuarioB))
                .containsExactly(UserMessage.from("Mensagem do B"));
    }

    @Test
    void memoriaRecriadaRecuperaOHistoricoComoNumReinicio() {
        ChatMemory antes = janela(usuarioA);
        antes.add(UserMessage.from("Meu pedido é o 7"));
        antes.add(AiMessage.from("Certo, pedido 7."));

        ChatMemory depois = janela(usuarioA); // nova instância, como após reiniciar a aplicação

        assertThat(depois.messages()).containsExactly(
                UserMessage.from("Meu pedido é o 7"), AiMessage.from("Certo, pedido 7."));
        assertThat(janela(usuarioB).messages()).isEmpty();
    }

    @Test
    void apagarRemoveSomenteOHistoricoDoUsuario() {
        store.updateMessages(usuarioA, List.of(UserMessage.from("A")));
        store.updateMessages(usuarioB, List.of(UserMessage.from("B")));

        store.deleteMessages(usuarioA);

        assertThat(store.getMessages(usuarioA)).isEmpty();
        assertThat(store.getMessages(usuarioB)).hasSize(1);
    }

    @Test
    void preservaChamadasDeFerramentaComAtributosEPensamento() {
        // O Gemini exige que a "thought signature" de cada chamada de ferramenta volte na próxima requisição.
        // O LangChain4j a guarda nos atributos do AiMessage, então ela precisa sobreviver ao banco.
        AiMessage chamada = AiMessage.builder()
                .thinking("vou consultar o cardápio")
                .toolExecutionRequests(List.of(dev.langchain4j.agent.tool.ToolExecutionRequest.builder()
                        .id("1").name("verCardapio").arguments("{}").build()))
                .attributes(java.util.Map.of("thinking_signature", "assinatura-xyz"))
                .build();
        List<ChatMessage> mensagens = List.of(UserMessage.from("cardápio?"), chamada,
                dev.langchain4j.data.message.ToolExecutionResultMessage.from("1", "verCardapio", "Moqueca..."));

        store.updateMessages(usuarioA, mensagens);

        AiMessage recuperada = (AiMessage) store.getMessages(usuarioA).get(1);
        assertThat(recuperada.attributes()).containsEntry("thinking_signature", "assinatura-xyz");
        assertThat(recuperada.thinking()).isEqualTo("vou consultar o cardápio");
        assertThat(recuperada.toolExecutionRequests()).extracting(r -> r.name()).containsExactly("verCardapio");
    }

    @Test
    void usuarioInexistenteNaoPodeGravar() {
        assertThatThrownBy(() -> store.updateMessages(9999L, List.of(UserMessage.from("x"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private ChatMemory janela(Long usuarioId) {
        return MessageWindowChatMemory.builder()
                .id(usuarioId)
                .maxMessages(20)
                .chatMemoryStore(store)
                .build();
    }
}
