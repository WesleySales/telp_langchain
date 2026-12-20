package br.com.restaurante.dto;

import br.com.restaurante.entities.Usuario;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Usuário do atendimento")
public record UsuarioResponseDTO(
        @Schema(example = "1") Long id,
        @Schema(example = "Ana Souza") String nome,
        @Schema(example = "71999990001") String telefone,
        LocalDateTime criadoEm) {

    public static UsuarioResponseDTO de(Usuario usuario) {
        return new UsuarioResponseDTO(usuario.getId(), usuario.getNome(), usuario.getTelefone(), usuario.getCriadoEm());
    }
}
