package br.com.restaurante.ai;

import br.com.restaurante.services.Atendente;
import br.com.restaurante.services.TipoModelo;

import java.util.Objects;

/** As duas instâncias do atendente, uma por modelo. */
public record AtendentesPorModelo(Atendente rapido, Atendente forte) {

    public AtendentesPorModelo {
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
