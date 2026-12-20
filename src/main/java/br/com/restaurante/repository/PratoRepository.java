package br.com.restaurante.repository;

import br.com.restaurante.entities.Prato;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PratoRepository extends JpaRepository<Prato, Long> {

    List<Prato> findByDisponivelTrueOrderByNomeAsc();

    Optional<Prato> findFirstByNomeIgnoreCase(String nome);

    List<Prato> findByNomeContainingIgnoreCase(String trecho);
}
