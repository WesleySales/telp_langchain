package br.com.restaurante.services;

import java.util.Objects;

/** As duas instâncias do atendente, uma por modelo. */
public record Atendentes(Atendente rapido, Atendente forte) {

    public Atendentes {
        Objects.requireNonNull(rapido, "rapido");
        Objects.requireNonNull(forte, "forte");
    }

    public Atendente para(TipoModelo modelo) {
        return switch (modelo) {
            case RAPIDO -> rapido;
            case FORTE -> forte;
        };
    }
}
