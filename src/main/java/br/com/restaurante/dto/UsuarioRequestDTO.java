package br.com.restaurante.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Dados para entrar no atendimento")
public record UsuarioRequestDTO(
        @Schema(example = "Ana Souza")
        @NotBlank(message = "Informe o nome") @Size(max = 120)
        String nome,
        @Schema(description = "Telefone com DDD; identifica o usuário", example = "(71) 99999-0001")
        @NotBlank(message = "Informe o telefone")
        @Pattern(regexp = "^[0-9()+\\-\\s]{8,20}$", message = "Telefone inválido")
        String telefone) {
}
