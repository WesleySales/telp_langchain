package br.com.restaurante.services;

public class UsuarioNaoEncontradoException extends RuntimeException {

    public UsuarioNaoEncontradoException(Long usuarioId) {
        super("Usuário " + usuarioId + " não encontrado. Entre primeiro com POST /usuarios.");
    }
}
