package br.com.restaurante.exceptions;

public class UsuarioNaoEncontradoException extends RuntimeException {

    public UsuarioNaoEncontradoException(Long usuarioId) {
        super("Usuário " + usuarioId + " não encontrado. Entre primeiro com POST /usuarios.");
    }
}
