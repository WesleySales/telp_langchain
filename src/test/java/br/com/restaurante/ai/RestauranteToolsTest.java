package br.com.restaurante.ai;

import br.com.restaurante.dto.ItemSolicitadoDTO;
import br.com.restaurante.entities.Pedido;
import br.com.restaurante.entities.StatusPedido;
import br.com.restaurante.entities.Usuario;
import br.com.restaurante.repository.PedidoRepository;
import br.com.restaurante.repository.UsuarioRepository;
import br.com.restaurante.services.CardapioService;
import br.com.restaurante.services.PedidoService;
import br.com.restaurante.services.ViaCepService;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.agent.tool.ToolSpecifications;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** Testa as ferramentas com os repositórios reais (H2) e o ViaCEP simulado. */
@DataJpaTest
@Import({RestauranteTools.class, PedidoService.class, CardapioService.class, RestauranteToolsTest.ViaCepFalso.class})
class RestauranteToolsTest {

    private static final String VIACEP = "https://viacep.test/ws";
    private static final String CEP_VALIDO = "40010000";
    private static final String CEP_INEXISTENTE = "99999999";

    @TestConfiguration
    static class ViaCepFalso {
        private final RestClient.Builder builder = RestClient.builder();

        @Bean
        MockRestServiceServer viaCepServer() {
            return MockRestServiceServer.bindTo(builder).ignoreExpectOrder(true).build();
        }

        @Bean
        ViaCepService viaCepService(MockRestServiceServer viaCepServer) {
            return new ViaCepService(builder, VIACEP);
        }
    }

    @Autowired
    RestauranteTools tools;
    @Autowired
    UsuarioRepository usuarioRepository;
    @Autowired
    PedidoRepository pedidoRepository;
    @Autowired
    MockRestServiceServer viaCep;

    Long ana;
    Long bruno;

    @BeforeEach
    void setUp() {
        ana = usuarioRepository.save(new Usuario("Ana", "71900000001")).getId();
        bruno = usuarioRepository.save(new Usuario("Bruno", "71900000002")).getId();

        viaCep.reset();
        viaCep.expect(ExpectedCount.manyTimes(), requestTo(VIACEP + "/" + CEP_VALIDO + "/json/"))
                .andRespond(withSuccess("""
                        {"cep":"40010-000","logradouro":"Avenida da França","bairro":"Comércio",
                         "localidade":"Salvador","uf":"BA","ddd":"71"}""", MediaType.APPLICATION_JSON));
        viaCep.expect(ExpectedCount.manyTimes(), requestTo(VIACEP + "/" + CEP_INEXISTENTE + "/json/"))
                .andRespond(withSuccess("{\"erro\": \"true\"}", MediaType.APPLICATION_JSON));
    }

    @Test
    void cardapioListaSoPratosDisponiveisComPreco() {
        String cardapio = tools.verCardapio();

        assertThat(cardapio).contains("Moqueca de Peixe", "Acarajé", "R$");
        assertThat(cardapio).doesNotContain("Sarapatel"); // indisponível no data.sql
    }

    @Test
    void buscarCepDevolveEnderecoDoViaCep() {
        assertThat(tools.buscarCep("40010-000")).contains("Avenida da França", "Salvador", "BA");
    }

    @Test
    void buscarCepInexistenteOuMalFormado() {
        assertThat(tools.buscarCep(CEP_INEXISTENTE)).contains("não existe");
        assertThat(tools.buscarCep("123")).contains("CEP inválido");
    }

    @Test
    void buscarCepComViaCepForaDoAr() {
        viaCep.reset();
        viaCep.expect(requestTo(VIACEP + "/" + CEP_VALIDO + "/json/"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThat(tools.buscarCep(CEP_VALIDO)).contains("Não consegui consultar o CEP");
    }

    @Test
    void criarPedidoGravaNoBancoComTotalEEnderecoDoViaCep() {
        String resposta = tools.criarPedido(ana,
                List.of(new ItemSolicitadoDTO("Acarajé", 2), new ItemSolicitadoDTO("moqueca de peixe", 1)),
                "40010-000", "nº 10");

        assertThat(resposta).contains("Pedido criado", "Total: R$");
        List<Pedido> pedidos = pedidoRepository.findByUsuarioIdOrderByCriadoEmDesc(ana);
        assertThat(pedidos).hasSize(1);
        Pedido pedido = pedidos.getFirst();
        assertThat(pedido.getStatus()).isEqualTo(StatusPedido.RECEBIDO);
        assertThat(pedido.getCep()).isEqualTo(CEP_VALIDO);
        assertThat(pedido.getEndereco()).contains("Avenida da França", "nº 10");
        assertThat(pedido.getTotal()).isEqualByComparingTo(new BigDecimal("125.90")); // 2 x 18,00 + 89,90
        assertThat(pedido.getItens()).hasSize(2);
    }

    @Test
    void criarPedidoRecusaCepInexistentePratoDesconhecidoEIndisponivel() {
        assertThat(tools.criarPedido(ana, List.of(new ItemSolicitadoDTO("Acarajé", 1)), CEP_INEXISTENTE, null))
                .contains("não foi encontrado");
        assertThat(tools.criarPedido(ana, List.of(new ItemSolicitadoDTO("Pizza", 1)), CEP_VALIDO, null))
                .contains("não existe no cardápio");
        assertThat(tools.criarPedido(ana, List.of(new ItemSolicitadoDTO("Sarapatel", 1)), CEP_VALIDO, null))
                .contains("indisponível");
        assertThat(tools.criarPedido(ana, List.of(new ItemSolicitadoDTO("Moqueca", 1)), CEP_VALIDO, null))
                .contains("pode ser", "Moqueca de Peixe", "Moqueca de Camarão");
        assertThat(tools.criarPedido(ana, List.of(), CEP_VALIDO, null))
                .contains("pelo menos um item");

        assertThat(pedidoRepository.findByUsuarioIdOrderByCriadoEmDesc(ana)).isEmpty();
    }

    @Test
    void statusPedidoSoMostraPedidosDoProprioUsuario() {
        Long numero = criarPedidoDaAna();

        assertThat(tools.statusPedido(ana, numero)).contains("Pedido nº " + numero, "RECEBIDO", "Acarajé");
        assertThat(tools.statusPedido(bruno, numero)).contains("Não encontrei o pedido");
    }

    @Test
    void meusPedidosListaApenasOsDoUsuario() {
        Long numero = criarPedidoDaAna();

        assertThat(tools.meusPedidos(ana)).contains("Pedido nº " + numero);
        assertThat(tools.meusPedidos(bruno)).contains("ainda não tem pedidos");
    }

    @Test
    void alterarPedidoTrocaItensERecalculaTotal() {
        Long numero = criarPedidoDaAna();

        String resposta = tools.alterarPedido(ana, numero,
                List.of(new ItemSolicitadoDTO("Abará", 2), new ItemSolicitadoDTO("Cocada Baiana", 1)));

        assertThat(resposta).contains("Pedido alterado", "Abará", "Cocada Baiana").doesNotContain("Acarajé");
        Pedido pedido = pedidoRepository.findById(numero).orElseThrow();
        assertThat(pedido.getTotal()).isEqualByComparingTo(new BigDecimal("41.90")); // 2 x 16,00 + 9,90
        Map<String, Integer> itens = pedido.getItens().stream()
                .collect(Collectors.toMap(i -> i.getPrato().getNome(), i -> i.getQuantidade()));
        assertThat(itens).containsExactlyInAnyOrderEntriesOf(Map.of("Abará", 2, "Cocada Baiana", 1));
    }

    @Test
    void alterarPedidoRecusaPedidoDeOutroUsuarioOuJaEmPreparo() {
        Long numero = criarPedidoDaAna();

        assertThat(tools.alterarPedido(bruno, numero, List.of(new ItemSolicitadoDTO("Abará", 1))))
                .contains("Não encontrei o pedido");

        Pedido pedido = pedidoRepository.findById(numero).orElseThrow();
        pedido.setStatus(StatusPedido.EM_PREPARO);
        pedidoRepository.save(pedido);

        assertThat(tools.alterarPedido(ana, numero, List.of(new ItemSolicitadoDTO("Abará", 1))))
                .contains("não pode mais ser alterado");
    }

    @Test
    void alterarPedidoComPratoInvalidoNaoMexeNosItens() {
        Long numero = criarPedidoDaAna();

        assertThat(tools.alterarPedido(ana, numero, List.of(new ItemSolicitadoDTO("Abará", 1), new ItemSolicitadoDTO("Pizza", 1))))
                .contains("não existe no cardápio");
        assertThat(pedidoRepository.findById(numero).orElseThrow().getItens())
                .extracting(i -> i.getPrato().getNome()).containsExactly("Acarajé");
    }

    @Test
    void usuarioIdNaoApareceNoSchemaEnviadoAoModelo() {
        List<ToolSpecification> specs = ToolSpecifications.toolSpecificationsFrom(RestauranteTools.class);

        assertThat(specs).extracting(ToolSpecification::name).containsExactlyInAnyOrder(
                "verCardapio", "buscarCep", "criarPedido", "statusPedido", "meusPedidos", "alterarPedido");
        specs.forEach(spec -> {
            if (spec.parameters() != null) {
                assertThat(spec.parameters().properties()).doesNotContainKey("usuarioId");
            }
        });
    }

    private Long criarPedidoDaAna() {
        tools.criarPedido(ana, List.of(new ItemSolicitadoDTO("Acarajé", 2)), CEP_VALIDO, null);
        return pedidoRepository.findByUsuarioIdOrderByCriadoEmDesc(ana).getFirst().getId();
    }
}
