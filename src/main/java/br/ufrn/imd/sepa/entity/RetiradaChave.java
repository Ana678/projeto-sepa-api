package br.ufrn.imd.sepa.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
public class RetiradaChave {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "pessoa_id", nullable = false)
    private Pessoa pessoa;

    @Column(nullable = false, updatable = false)
    private LocalDateTime retiradaEm;

    @Column(nullable = false)
    private boolean bloqueada;

    private LocalDateTime verificadaEm;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public Pessoa getPessoa() {
        return pessoa;
    }

    public void setPessoa(Pessoa pessoa) {
        this.pessoa = pessoa;
    }

    public LocalDateTime getRetiradaEm() {
        return retiradaEm;
    }

    public void setRetiradaEm(LocalDateTime retiradaEm) {
        this.retiradaEm = retiradaEm;
    }

    public boolean isBloqueada() {
        return bloqueada;
    }

    public void setBloqueada(boolean bloqueada) {
        this.bloqueada = bloqueada;
    }

    public LocalDateTime getVerificadaEm() {
        return verificadaEm;
    }

    public void setVerificadaEm(LocalDateTime verificadaEm) {
        this.verificadaEm = verificadaEm;
    }
}
