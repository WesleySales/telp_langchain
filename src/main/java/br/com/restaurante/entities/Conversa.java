package br.com.restaurante.entities;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Histórico de mensagens de um usuário, serializado em JSON pelo LangChain4j.
 * Existe no máximo uma conversa por usuário.
 */
@Entity
@Table(name = "conversa")
public class Conversa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false, unique = true)
    private Usuario usuario;

    @Lob
    @Column(name = "mensagens_json", nullable = false)
    private String mensagensJson;

    @Column(name = "atualizado_em", nullable = false)
    private LocalDateTime atualizadoEm;

    protected Conversa() {
    }

    public Conversa(Usuario usuario, String mensagensJson) {
        this.usuario = usuario;
        this.mensagensJson = mensagensJson;
    }

    @PrePersist
    @PreUpdate
    void aoSalvar() {
        atualizadoEm = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public String getMensagensJson() {
        return mensagensJson;
    }

    public void setMensagensJson(String mensagensJson) {
        this.mensagensJson = mensagensJson;
    }

    public LocalDateTime getAtualizadoEm() {
        return atualizadoEm;
    }
}
