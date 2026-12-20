package br.com.restaurante.dto;

import dev.langchain4j.model.output.structured.Description;

/** Item pedido pelo cliente, como o modelo extrai da conversa. */
public record ItemSolicitadoDTO(
        @Description("Nome do prato exatamente como aparece no cardápio") String prato,
        @Description("Quantidade desejada, maior que zero") int quantidade) {
}
