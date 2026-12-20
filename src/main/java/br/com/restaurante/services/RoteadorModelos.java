package br.com.restaurante.services;

/**
 * Decide qual modelo atende uma mensagem. A implementação atual é por regras
 * ({@link RoteadorPorRegras}); dá para trocar por um classificador com LLM
 * criando outro bean que implemente esta interface.
 */
public interface RoteadorModelos {

    Decisao rotear(String mensagem);

    /** Modelo escolhido e o motivo, que aparece no log. */
    record Decisao(TipoModelo modelo, String motivo) {
    }
}
