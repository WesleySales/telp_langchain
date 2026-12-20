package br.com.restaurante.dto;

import java.util.List;

public record ErroDTO(int status, String mensagem, List<String> detalhes) {

    public ErroDTO(int status, String mensagem) {
        this(status, mensagem, List.of());
    }
}
