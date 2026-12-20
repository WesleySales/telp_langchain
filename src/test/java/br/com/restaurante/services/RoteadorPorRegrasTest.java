package br.com.restaurante.services;

import br.com.restaurante.config.RoteadorProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RoteadorPorRegrasTest {

    private final RoteadorModelos roteador = new RoteadorPorRegras(new RoteadorProperties(200,
            List.of("reclama", "troca", "trocar", "alter", "cancel", "errad", "atras", "péssim")));

    @ParameterizedTest
    @ValueSource(strings = {
            "Oi, boa noite!",
            "Qual o cardápio de hoje?",
            "Quanto custa a moqueca?",
            "Quero 2 acarajés, CEP 40010-000",
            "Qual o status do pedido 3?"
    })
    void mensagensSimplesVaoParaOModeloRapido(String mensagem) {
        assertThat(roteador.rotear(mensagem).modelo()).isEqualTo(TipoModelo.RAPIDO);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Quero fazer uma reclamação",
            "Pode trocar o vatapá por caruru?",
            "Preciso alterar meu pedido",
            "Quero CANCELAR o pedido 5",
            "Veio o prato errado",
            "Meu pedido está atrasado",
            "Atendimento PÉSSIMO",
            "atendimento pessimo"
    })
    void reclamacoesEAlteracoesVaoParaOModeloForte(String mensagem) {
        assertThat(roteador.rotear(mensagem).modelo()).isEqualTo(TipoModelo.FORTE);
    }

    @Test
    void mensagemLongaVaiParaOModeloForte() {
        String longa = "Gostaria de saber mais sobre o restaurante ".repeat(6);

        RoteadorModelos.Decisao decisao = roteador.rotear(longa);

        assertThat(decisao.modelo()).isEqualTo(TipoModelo.FORTE);
        assertThat(decisao.motivo()).contains("mensagem longa");
    }

    @Test
    void mensagemNoLimiteDeTamanhoContinuaSimples() {
        assertThat(roteador.rotear("a".repeat(200)).modelo()).isEqualTo(TipoModelo.RAPIDO);
        assertThat(roteador.rotear("a".repeat(201)).modelo()).isEqualTo(TipoModelo.FORTE);
    }

    @Test
    void palavraChaveSoCasaNoInicioDaPalavra() {
        // "destroca" não começa com "troca"
        assertThat(roteador.rotear("destroca").modelo()).isEqualTo(TipoModelo.RAPIDO);
    }

    @Test
    void decisaoInformaOMotivo() {
        assertThat(roteador.rotear("quero trocar o item").motivo()).contains("trocar");
        assertThat(roteador.rotear("oi").motivo()).isEqualTo("mensagem simples");
    }

    @Test
    void mensagemNulaOuVaziaVaiParaORapido() {
        assertThat(roteador.rotear(null).modelo()).isEqualTo(TipoModelo.RAPIDO);
        assertThat(roteador.rotear("   ").modelo()).isEqualTo(TipoModelo.RAPIDO);
    }
}
