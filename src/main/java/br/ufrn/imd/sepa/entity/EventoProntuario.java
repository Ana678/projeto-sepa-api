package br.ufrn.imd.sepa.entity;

import br.ufrn.imd.sepa.enums.AcaoEventoProntuario;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
public class EventoProntuario {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "prontuario_id", nullable = false)
    private Prontuario prontuario;

    @ManyToOne(optional = false)
    @JoinColumn(name = "autor_id", nullable = false)
    private Pessoa autor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AcaoEventoProntuario acao;

    @Column(length = 2000)
    private String comentario;

    @Column(nullable = false, updatable = false)
    private LocalDateTime ocorridoEm;

    @Column(nullable = false)
    private int sequencia;

    @PrePersist
    protected void prePersist() {
        if (ocorridoEm == null) ocorridoEm = LocalDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public Prontuario getProntuario() {
        return prontuario;
    }

    public void setProntuario(Prontuario prontuario) {
        this.prontuario = prontuario;
    }

    public Pessoa getAutor() {
        return autor;
    }

    public void setAutor(Pessoa autor) {
        this.autor = autor;
    }

    public AcaoEventoProntuario getAcao() {
        return acao;
    }

    public void setAcao(AcaoEventoProntuario acao) {
        this.acao = acao;
    }

    public String getComentario() {
        return comentario;
    }

    public void setComentario(String comentario) {
        this.comentario = comentario;
    }

    public LocalDateTime getOcorridoEm() {
        return ocorridoEm;
    }

    public void setOcorridoEm(LocalDateTime ocorridoEm) {
        this.ocorridoEm = ocorridoEm;
    }

    public int getSequencia() {
        return sequencia;
    }

    public void setSequencia(int sequencia) {
        this.sequencia = sequencia;
    }

}
