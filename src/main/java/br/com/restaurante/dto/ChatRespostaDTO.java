package br.com.restaurante.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Resposta do atendente")
public record ChatRespostaDTO(
        @Schema(description = "Texto da resposta", example = "Temos moqueca, acarajé, bobó...")
        String resposta,
        @Schema(description = "Modelo que respondeu", allowableValues = {"rapido", "forte"}, example = "rapido")
        String modelo,
        @Schema(description = "Ferramentas chamadas pelo modelo nesta mensagem", example = "[\"verCardapio\"]")
        List<String> ferramentas) {
}
