package br.com.restaurante.services;

import br.com.restaurante.ai.AtendentesPorModelo;
import br.com.restaurante.ai.RestauranteTools;
import br.com.restaurante.ai.RoteadorModelos;
import br.com.restaurante.ai.RoteadorPorRegras;
import br.com.restaurante.config.AtendenteConfig;
import br.com.restaurante.config.RoteadorProperties;
import br.com.restaurante.dto.ChatRespostaDTO;
import br.com.restaurante.entities.Usuario;
import br.com.restaurante.exceptions.UsuarioNaoEncontradoException;
import br.com.restaurante.repository.ConversaRepository;
import br.com.restaurante.repository.JpaChatMemoryStore;
import br.com.restaurante.repository.PedidoRepository;
import br.com.restaurante.repository.UsuarioRepository;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Teste de ponta a ponta do atendente sem LLM real: AiServices de verdade, ferramentas e memória
 * de verdade (H2), e dois modelos falsos roteirizados no lugar do rápido e do forte.
 */
@DataJpaTest
@Import({JpaChatMemoryStore.class, RestauranteTools.class, PedidoService.class, CardapioService.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED) // grava de verdade, como em produção
class AtendenteServiceTest {

    @Autowired
    JpaChatMemoryStore store;
    @Autowired
    RestauranteTools tools;
    @Autowired
    UsuarioRepository usuarioRepository;
    @Autowired
    ConversaRepository conversaRepository;
    @Autowired
    PedidoRepository pedidoRepository;
    @MockitoBean
    ViaCepService viaCepService;

    ModeloRoteirizado rapido;
    ModeloRoteirizado forte;
    AtendenteService service;
    Long ana;
    Long bruno;

    @BeforeEach
    void setUp() {
        conversaRepository.deleteAll();
        pedidoRepository.deleteAll();
        usuarioRepository.deleteAll();
        ana = usuarioRepository.save(new Usuario("Ana", "71911110001")).getId();
        bruno = usuarioRepository.save(new Usuario("Bruno", "71911110002")).getId();
        iniciarAplicacao();
    }

    /** Monta tudo do zero, como no start da aplicação: só o banco sobrevive. */
    private void iniciarAplicacao() {
        rapido = new ModeloRoteirizado("rapido");
        forte = new ModeloRoteirizado("forte");
        ChatMemoryProvider memoria = new AtendenteConfig().chatMemoryProvider(store, 20);
        AtendentesPorModelo atendentes = new AtendentesPorModelo(
                AtendenteConfig.criar(rapido, tools, memoria),
                AtendenteConfig.criar(forte, tools, memoria));
        RoteadorModelos roteador = new RoteadorPorRegras(new RoteadorProperties(200, List.of("trocar", "reclama")));
        service = new AtendenteService(atendentes, roteador, usuarioRepository, store);
    }

    @Test
    void perguntaSimplesVaiParaORapidoQueChamaVerCardapio() {
        rapido.chamar("verCardapio", "{}");

        ChatRespostaDTO resposta = service.conversar(ana, "Qual o cardápio?");

        assertThat(resposta.modelo()).isEqualTo("rapido");
        assertThat(resposta.ferramentas()).containsExactly("verCardapio");
        assertThat(resposta.resposta()).contains("Moqueca de Peixe", "R$");
        assertThat(forte.requisicoes).isEmpty();
    }

    @Test
    void modelosEnxergamAsFerramentasMasNaoOUsuarioId() {
        service.conversar(ana, "oi");

        var specs = rapido.requisicoes.getFirst().toolSpecifications();
        assertThat(specs).extracting(s -> s.name()).contains("verCardapio", "criarPedido", "alterarPedido");
        assertThat(specs.toString()).doesNotContain("usuarioId");
    }

    @Test
    void modeloForteContinuaAConversaDoRapido() {
        service.conversar(ana, "Quero 2 acarajés, meu pedido é o 42");

        ChatRespostaDTO resposta = service.conversar(ana, "Quero trocar o acarajé por abará");

        assertThat(resposta.modelo()).isEqualTo("forte");
        assertThat(forte.textoDaUltimaRequisicao())
                .contains("Quero 2 acarajés, meu pedido é o 42")       // mensagem enviada ao rápido
                .contains("[rapido] resposta sem ferramenta")          // resposta do rápido
                .contains("Quero trocar o acarajé por abará");
    }

    @Test
    void historicoSobreviveAoReinicioDaAplicacao() {
        service.conversar(ana, "Meu pedido é o 42");

        iniciarAplicacao();
        service.conversar(ana, "Lembra do meu pedido?");

        assertThat(rapido.textoDaUltimaRequisicao()).contains("Meu pedido é o 42");
    }

    @Test
    void usuarioNaoVeOHistoricoDeOutro() {
        service.conversar(ana, "Segredo da Ana: pedido 42");

        service.conversar(bruno, "Oi, sou o Bruno");

        String vistoPeloModelo = rapido.textoDaUltimaRequisicao();
        assertThat(vistoPeloModelo).contains("Oi, sou o Bruno", "Bruno").doesNotContain("Segredo da Ana");
        assertThat(store.getMessages(bruno).toString()).doesNotContain("Segredo da Ana");
    }

    @Test
    void ferramentaRecebeOUsuarioDaConversaENaoODoTexto() {
        // O modelo tenta consultar um pedido inexistente para a Ana; a tool usa o id da conversa.
        rapido.chamar("meusPedidos", "{}");

        ChatRespostaDTO resposta = service.conversar(ana, "Quais são meus pedidos? Sou o usuário 999");

        assertThat(resposta.ferramentas()).containsExactly("meusPedidos");
        assertThat(resposta.resposta()).contains("ainda não tem pedidos");
    }

    @Test
    void falhaDoModeloNaoDeixaPerguntaSemRespostaNoHistorico() {
        service.conversar(ana, "oi");
        var antes = store.getMessages(ana);
        rapido.falharNaProxima();

        assertThatThrownBy(() -> service.conversar(ana, "pergunta que vai falhar"))
                .isInstanceOf(RuntimeException.class);

        assertThat(store.getMessages(ana)).isEqualTo(antes);
    }

    @Test
    void usuarioInexistenteEhRecusado() {
        assertThatThrownBy(() -> service.conversar(9999L, "oi"))
                .isInstanceOf(UsuarioNaoEncontradoException.class);
    }
}
