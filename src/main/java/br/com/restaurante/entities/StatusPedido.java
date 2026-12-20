package br.com.restaurante.entities;

public enum StatusPedido {
    RECEBIDO,
    EM_PREPARO,
    SAIU_PARA_ENTREGA,
    ENTREGUE,
    CANCELADO;

    /** Só dá para alterar itens enquanto a cozinha não começou. */
    public boolean permiteAlteracao() {
        return this == RECEBIDO;
    }
}
