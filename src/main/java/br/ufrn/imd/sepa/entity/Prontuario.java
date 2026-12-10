package br.ufrn.imd.sepa.entity;

import br.ufrn.imd.sepa.enums.StatusProntuario;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.*;

@Entity
public class Prontuario {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(optional = false)
    @JoinColumn(name = "sessao_id", nullable = false, unique = true)
    private SessaoFicha sessao;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String texto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatusProntuario status;

    @Column(nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    @Column(nullable = false)
    private LocalDateTime atualizadoEm;

    @OneToMany(mappedBy = "prontuario", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ocorridoEm ASC")
    private List<EventoProntuario> eventos;

    @PrePersist
    protected void prePersist() {
        LocalDateTime agora = LocalDateTime.now();
        if (criadoEm == null) criadoEm = agora;
        if (atualizadoEm == null) atualizadoEm = agora;
        if (status == null) status = StatusProntuario.RASCUNHO;
    }

    @PreUpdate
    protected void preUpdate() {
        atualizadoEm = LocalDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public SessaoFicha getSessao() {
        return sessao;
    }

    public void setSessao(SessaoFicha sessao) {
        this.sessao = sessao;
    }

    public String getTexto() {
        return texto;
    }

    public void setTexto(String texto) {
        this.texto = texto;
    }

    public StatusProntuario getStatus() {
        return status;
    }

    public void setStatus(StatusProntuario status) {
        this.status = status;
    }

    public LocalDateTime getCriadoEm() {
        return criadoEm;
    }

    public void setCriadoEm(LocalDateTime criadoEm) {
        this.criadoEm = criadoEm;
    }

    public LocalDateTime getAtualizadoEm() {
        return atualizadoEm;
    }

    public void setAtualizadoEm(LocalDateTime atualizadoEm) {
        this.atualizadoEm = atualizadoEm;
    }

    public List<EventoProntuario> getEventos() {
        return eventos;
    }

    public void setEventos(List<EventoProntuario> eventos) {
        this.eventos = eventos;
    }

}
