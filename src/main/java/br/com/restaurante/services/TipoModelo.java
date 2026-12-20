package br.com.restaurante.services;

/** Os dois modelos disponíveis. O valor em minúsculas é o que a API devolve no campo "modelo". */
public enum TipoModelo {
    RAPIDO,
    FORTE;

    public String rotulo() {
        return name().toLowerCase();
    }
}
