package br.com.restaurante.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Mensagem do histórico salvo da conversa")
public record MensagemHistoricoDTO(
        @Schema(allowableValues = {"cliente", "atendente"}) String autor,
        String texto) {
}
