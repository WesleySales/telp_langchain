package br.com.restaurante.services;

import br.com.restaurante.dto.EnderecoDTO;
import br.com.restaurante.dto.ItemSolicitadoDTO;
import br.com.restaurante.entities.Pedido;
import br.com.restaurante.entities.Usuario;
import br.com.restaurante.exceptions.RegraNegocioException;
import br.com.restaurante.repository.PedidoRepository;
import br.com.restaurante.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Regras de pedido. Toda operação recebe o id do usuário dono do pedido. */
@Service
@Transactional
public class PedidoService {

    private final PedidoRepository pedidoRepository;
    private final UsuarioRepository usuarioRepository;
    private final CardapioService cardapioService;
    private final ViaCepService viaCepService;

    public PedidoService(PedidoRepository pedidoRepository, UsuarioRepository usuarioRepository,
                         CardapioService cardapioService, ViaCepService viaCepService) {
        this.pedidoRepository = pedidoRepository;
        this.usuarioRepository = usuarioRepository;
        this.cardapioService = cardapioService;
        this.viaCepService = viaCepService;
    }

    public Pedido criar(Long usuarioId, List<ItemSolicitadoDTO> itens, String cep, String complemento) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RegraNegocioException("Usuário não encontrado."));
        validarItens(itens);

        // O CEP é sempre validado aqui, mesmo que o modelo já tenha chamado buscarCep.
        EnderecoDTO endereco = viaCepService.buscar(cep)
                .orElseThrow(() -> new RegraNegocioException("O CEP " + cep + " não foi encontrado."));
        String enderecoCompleto = endereco.formatado()
                + (complemento == null || complemento.isBlank() ? "" : " (" + complemento.strip() + ")");

        Pedido pedido = new Pedido(usuario, ViaCepService.normalizarCep(cep).orElseThrow(), enderecoCompleto);
        itens.forEach(item -> pedido.adicionarItem(cardapioService.encontrar(item.prato()), item.quantidade()));
        return pedidoRepository.save(pedido);
    }

    @Transactional(readOnly = true)
    public Pedido buscarDoUsuario(Long usuarioId, Long numero) {
        if (numero == null) {
            throw new RegraNegocioException("Informe o número do pedido.");
        }
        return pedidoRepository.findByIdAndUsuarioId(numero, usuarioId)
                .orElseThrow(() -> new RegraNegocioException("Não encontrei o pedido " + numero + " entre os seus pedidos."));
    }

    @Transactional(readOnly = true)
    public List<Pedido> listarDoUsuario(Long usuarioId) {
        return pedidoRepository.findByUsuarioIdOrderByCriadoEmDesc(usuarioId);
    }

    /** Substitui os itens do pedido pela nova lista completa. */
    public Pedido alterarItens(Long usuarioId, Long numero, List<ItemSolicitadoDTO> novosItens) {
        Pedido pedido = buscarDoUsuario(usuarioId, numero);
        if (!pedido.getStatus().permiteAlteracao()) {
            throw new RegraNegocioException("O pedido " + numero + " está com status " + pedido.getStatus()
                    + " e não pode mais ser alterado.");
        }
        validarItens(novosItens);
        // Resolve todos os pratos antes de mexer no pedido, para não deixá-lo pela metade.
        var pratos = novosItens.stream().map(i -> cardapioService.encontrar(i.prato())).toList();
        pedido.limparItens();
        for (int i = 0; i < novosItens.size(); i++) {
            pedido.adicionarItem(pratos.get(i), novosItens.get(i).quantidade());
        }
        return pedidoRepository.save(pedido);
    }

    private static void validarItens(List<ItemSolicitadoDTO> itens) {
        if (itens == null || itens.isEmpty()) {
            throw new RegraNegocioException("O pedido precisa ter pelo menos um item.");
        }
        for (ItemSolicitadoDTO item : itens) {
            if (item.quantidade() <= 0) {
                throw new RegraNegocioException("Quantidade inválida para '" + item.prato() + "'.");
            }
        }
    }
}
