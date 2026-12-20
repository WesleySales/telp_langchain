package br.com.restaurante.services;

import br.com.restaurante.dto.ItemSolicitadoDTO;
import br.com.restaurante.entities.ItemPedido;
import br.com.restaurante.entities.Pedido;
import br.com.restaurante.entities.Prato;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Ferramentas que o modelo pode chamar.
 * <p>
 * O id do usuário chega por {@link ToolMemoryId}: é o mesmo {@code @MemoryId} da conversa, preenchido
 * pela aplicação. Ele não aparece no schema enviado ao modelo, então o cliente não consegue
 * agir em nome de outro usuário digitando um id.
 * <p>
 * Esta classe não tem {@code @Transactional} de propósito: o LangChain4j procura os {@code @Tool}
 * por reflexão, e um proxy do Spring esconderia as anotações. As transações ficam nos serviços.
 */
@Component
public class RestauranteTools {

    private static final Logger log = LoggerFactory.getLogger(RestauranteTools.class);
    private static final Locale PT_BR = Locale.of("pt", "BR");

    private final CardapioService cardapioService;
    private final PedidoService pedidoService;
    private final ViaCepService viaCepService;

    public RestauranteTools(CardapioService cardapioService, PedidoService pedidoService, ViaCepService viaCepService) {
        this.cardapioService = cardapioService;
        this.pedidoService = pedidoService;
        this.viaCepService = viaCepService;
    }

    @Tool("Lista os pratos disponíveis no cardápio, com descrição e preço. Use sempre que o cliente perguntar o que tem ou quanto custa.")
    public String verCardapio() {
        List<Prato> pratos = cardapioService.pratosDisponiveis();
        if (pratos.isEmpty()) {
            return "Nenhum prato disponível no momento.";
        }
        return pratos.stream()
                .map(p -> "- " + p.getNome() + " (" + moeda(p.getPreco()) + "): " + p.getDescricao())
                .collect(Collectors.joining("\n", "Cardápio de hoje:\n", ""));
    }

    @Tool("Consulta um CEP brasileiro no ViaCEP e devolve o endereço. Use para validar o CEP de entrega.")
    public String buscarCep(@P("CEP com 8 dígitos, com ou sem hífen") String cep) {
        return executar("buscarCep", () -> viaCepService.buscar(cep)
                .map(e -> "CEP válido: " + e.formatado())
                .orElse("O CEP " + cep + " não existe. Peça ao cliente para conferir."));
    }

    @Tool("Cria um pedido de entrega para o cliente atual. Só chame depois que o cliente confirmar os itens e informar o CEP.")
    public String criarPedido(@ToolMemoryId Long usuarioId,
                              @P("Itens do pedido, com o nome do prato como está no cardápio e a quantidade") List<ItemSolicitadoDTO> itens,
                              @P("CEP de entrega") String cep,
                              @P(value = "Número da casa e complemento do endereço, se o cliente informou", required = false) String complemento) {
        return executar("criarPedido", () -> {
            Pedido pedido = pedidoService.criar(usuarioId, itens, cep, complemento);
            log.info("Pedido {} criado para o usuário {} (total {})", pedido.getId(), usuarioId, pedido.getTotal());
            return "Pedido criado!\n" + descrever(pedido);
        });
    }

    @Tool("Consulta o status e os itens de um pedido do cliente atual pelo número do pedido.")
    public String statusPedido(@ToolMemoryId Long usuarioId, @P("Número do pedido") Long numero) {
        return executar("statusPedido", () -> descrever(pedidoService.buscarDoUsuario(usuarioId, numero)));
    }

    @Tool("Lista os pedidos do cliente atual, do mais recente para o mais antigo. Use quando ele não souber o número do pedido.")
    public String meusPedidos(@ToolMemoryId Long usuarioId) {
        List<Pedido> pedidos = pedidoService.listarDoUsuario(usuarioId);
        if (pedidos.isEmpty()) {
            return "O cliente ainda não tem pedidos.";
        }
        return pedidos.stream().map(RestauranteTools::descrever).collect(Collectors.joining("\n\n"));
    }

    @Tool("""
            Altera os itens de um pedido do cliente atual que ainda não entrou em preparo.
            Informe a lista COMPLETA de itens como o pedido deve ficar (os itens atuais são substituídos).
            Antes, consulte o pedido com statusPedido para saber os itens atuais.""")
    public String alterarPedido(@ToolMemoryId Long usuarioId,
                                @P("Número do pedido") Long numero,
                                @P("Lista completa de itens após a alteração") List<ItemSolicitadoDTO> novosItens) {
        return executar("alterarPedido", () -> {
            Pedido pedido = pedidoService.alterarItens(usuarioId, numero, novosItens);
            log.info("Pedido {} alterado pelo usuário {} (novo total {})", pedido.getId(), usuarioId, pedido.getTotal());
            return "Pedido alterado!\n" + descrever(pedido);
        });
    }

    /** Erros de negócio viram texto para o modelo explicar ao cliente, em vez de derrubar a conversa. */
    private static String executar(String ferramenta, Supplier<String> acao) {
        try {
            return acao.get();
        } catch (RegraNegocioException e) {
            log.info("Ferramenta {} recusou: {}", ferramenta, e.getMessage());
            return "Não foi possível concluir: " + e.getMessage();
        }
    }

    static String descrever(Pedido pedido) {
        String itens = pedido.getItens().stream()
                .map(RestauranteTools::descrever)
                .collect(Collectors.joining("\n"));
        return "Pedido nº " + pedido.getId()
                + "\nStatus: " + pedido.getStatus()
                + "\nItens:\n" + itens
                + "\nTotal: " + moeda(pedido.getTotal())
                + "\nEntrega: " + pedido.getEndereco();
    }

    private static String descrever(ItemPedido item) {
        return "- " + item.getQuantidade() + "x " + item.getPrato().getNome()
                + " (" + moeda(item.getPrecoUnitario()) + " cada)";
    }

    private static String moeda(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(PT_BR).format(valor);
    }
}
