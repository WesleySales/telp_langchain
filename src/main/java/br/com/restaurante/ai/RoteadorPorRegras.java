package br.com.restaurante.ai;

import br.com.restaurante.config.RoteadorProperties;
import br.com.restaurante.services.Textos;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Roteamento por regras simples:
 * <ul>
 *   <li>mensagem longa (acima de {@code roteador.tamanho-maximo-simples} caracteres) → modelo forte;</li>
 *   <li>alguma palavra começa com uma palavra-chave de reclamação/alteração → modelo forte;</li>
 *   <li>caso contrário → modelo rápido.</li>
 * </ul>
 * A comparação ignora maiúsculas e acentos.
 */
@Service
public class RoteadorPorRegras implements RoteadorModelos {

    private static final Pattern NAO_PALAVRA = Pattern.compile("[^\\p{L}\\p{N}]+");

    private final int tamanhoMaximoSimples;
    private final List<String> palavrasChave;

    public RoteadorPorRegras(RoteadorProperties properties) {
        this.tamanhoMaximoSimples = properties.tamanhoMaximoSimples();
        this.palavrasChave = properties.palavrasChaveComplexas().stream()
                .map(RoteadorPorRegras::normalizar)
                .filter(p -> !p.isBlank())
                .toList();
    }

    @Override
    public Decisao rotear(String mensagem) {
        String texto = mensagem == null ? "" : mensagem.strip();

        if (texto.length() > tamanhoMaximoSimples) {
            return new Decisao(TipoModelo.FORTE, "mensagem longa (" + texto.length() + " caracteres)");
        }

        for (String palavra : NAO_PALAVRA.split(normalizar(texto))) {
            for (String chave : palavrasChave) {
                if (!palavra.isEmpty() && palavra.startsWith(chave)) {
                    return new Decisao(TipoModelo.FORTE, "palavra-chave '" + chave + "' em '" + palavra + "'");
                }
            }
        }

        return new Decisao(TipoModelo.RAPIDO, "mensagem simples");
    }

    private static String normalizar(String texto) {
        return Textos.normalizar(texto);
    }
}
