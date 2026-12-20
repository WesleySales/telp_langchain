package br.com.restaurante.repository;

import br.com.restaurante.entities.Conversa;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ConversaRepository extends JpaRepository<Conversa, Long> {

    Optional<Conversa> findByUsuarioId(Long usuarioId);

    void deleteByUsuarioId(Long usuarioId);
}
