package br.com.restaurante.services;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Utilitários de texto usados para comparar entradas em linguagem natural. */
public final class Textos {

    private static final Pattern ACENTOS = Pattern.compile("\\p{M}+");

    private Textos() {
    }

    /** Minúsculas, sem acentos e sem espaços nas pontas. */
    public static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        String semAcento = ACENTOS.matcher(Normalizer.normalize(texto, Normalizer.Form.NFD)).replaceAll("");
        return semAcento.toLowerCase(Locale.ROOT).strip();
    }
}
