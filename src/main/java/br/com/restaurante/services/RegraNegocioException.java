package br.com.restaurante.services;

/** Erro de regra de negócio cuja mensagem pode ser mostrada ao cliente. */
public class RegraNegocioException extends RuntimeException {

    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}
