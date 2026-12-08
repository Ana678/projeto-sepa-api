package br.ufrn.imd.sepa.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Prorrogação do atendimento por mais 1 ano. Cada usuário atendido tem no máximo uma. */
@Entity
public class ProrrogacaoAtendimento {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, unique = true)
    private UsuarioAtendido usuario;

    @Column(nullable = false, length = 150)
    private String autorizadaPor;

    @Column(nullable = false)
    private LocalDate autorizadaEm;

    @Column(nullable = false, length = 1000)
    private String motivo;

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

    public String getAutorizadaPor() {
        return autorizadaPor;
    }

    public void setAutorizadaPor(String autorizadaPor) {
        this.autorizadaPor = autorizadaPor;
    }

    public LocalDate getAutorizadaEm() {
        return autorizadaEm;
    }

    public void setAutorizadaEm(LocalDate autorizadaEm) {
        this.autorizadaEm = autorizadaEm;
    }

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(String motivo) {
        this.motivo = motivo;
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
