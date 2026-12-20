package br.com.restaurante.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Mensagem do cliente para o atendente")
public record ChatRequestDTO(
        @Schema(description = "Id devolvido por POST /usuarios", example = "1")
        @NotNull(message = "Informe o usuarioId")
        Long usuarioId,
        @Schema(example = "Qual o cardápio de hoje?")
        @NotBlank(message = "Informe a mensagem") @Size(max = 2000, message = "Mensagem muito longa (máx. 2000 caracteres)")
        String mensagem) {
}
