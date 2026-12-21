package br.com.restaurante.ai;

public enum TipoModelo {
    RAPIDO,
    FORTE;

    public String rotulo() {
        return name().toLowerCase();
    }
}
