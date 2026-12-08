package br.ufrn.imd.sepa.entity;

import br.ufrn.imd.sepa.enums.Desfecho;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Uma mudança na situação do caso, com a data e a observação de quem registrou. O histórico fica para quem assumir a
 * função depois; a última mudança é a situação atual do usuário.
 */
@Entity
public class MudancaSituacao {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private UsuarioAtendido usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private Desfecho desfecho1;

    @Enumerated(EnumType.STRING)
    @Column(length = 40)
    private Desfecho desfecho2;

    /** Quando a situação mudou (pode ser antes do registro). */
    @Column(nullable = false)
    private LocalDate data;

    @Column(nullable = false, length = 1000)
    private String observacao;

    @ManyToOne(optional = false)
    @JoinColumn(name = "registrada_por_id", nullable = false)
    private Pessoa registradaPor;

    @Column(nullable = false, updatable = false)
    private LocalDateTime registradaEm;

    @PrePersist
    protected void prePersist() {
        if (registradaEm == null) registradaEm = LocalDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public UsuarioAtendido getUsuario() {
        return usuario;
    }

    public void setUsuario(UsuarioAtendido usuario) {
        this.usuario = usuario;
    }

    public Desfecho getDesfecho1() {
        return desfecho1;
    }

    public void setDesfecho1(Desfecho desfecho1) {
        this.desfecho1 = desfecho1;
    }

    public Desfecho getDesfecho2() {
        return desfecho2;
    }

    public void setDesfecho2(Desfecho desfecho2) {
        this.desfecho2 = desfecho2;
    }

    public LocalDate getData() {
        return data;
    }

    public void setData(LocalDate data) {
        this.data = data;
    }

    public String getObservacao() {
        return observacao;
    }

    public void setObservacao(String observacao) {
        this.observacao = observacao;
    }

    public Pessoa getRegistradaPor() {
        return registradaPor;
    }

    public void setRegistradaPor(Pessoa registradaPor) {
        this.registradaPor = registradaPor;
    }

    public LocalDateTime getRegistradaEm() {
        return registradaEm;
    }

    public void setRegistradaEm(LocalDateTime registradaEm) {
        this.registradaEm = registradaEm;
    }
}
