package br.com.restaurante.repository;

import br.com.restaurante.entities.Pedido;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {

    Optional<Pedido> findByIdAndUsuarioId(Long id, Long usuarioId);

    List<Pedido> findByUsuarioIdOrderByCriadoEmDesc(Long usuarioId);
}
