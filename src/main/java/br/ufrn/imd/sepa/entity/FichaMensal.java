package br.ufrn.imd.sepa.entity;

import br.ufrn.imd.sepa.enums.StatusFicha;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"vinculo_id", "referencia"}))
public class FichaMensal {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "vinculo_id", nullable = false)
    private Vinculo vinculo;

    @Column(nullable = false)
    private LocalDate referencia;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatusFicha status;

    private LocalDateTime enviadaEm;

    @Column(length = 1000)
    private String justificativaSemAtendimento;

    @OneToMany(mappedBy = "ficha", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LinhaFicha> linhas;

    @PrePersist
    protected void prePersist() {
        if (status == null) {
            status = StatusFicha.RASCUNHO;
        }
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public Vinculo getVinculo() {
        return vinculo;
    }

    public void setVinculo(Vinculo vinculo) {
        this.vinculo = vinculo;
    }

    public LocalDate getReferencia() {
        return referencia;
    }

    public void setReferencia(LocalDate referencia) {
        this.referencia = referencia;
    }

    public StatusFicha getStatus() {
        return status;
    }

    public void setStatus(StatusFicha status) {
        this.status = status;
    }

    public LocalDateTime getEnviadaEm() {
        return enviadaEm;
    }

    public void setEnviadaEm(LocalDateTime enviadaEm) {
        this.enviadaEm = enviadaEm;
    }

    public String getJustificativaSemAtendimento() {
        return justificativaSemAtendimento;
    }

    public void setJustificativaSemAtendimento(String justificativaSemAtendimento) {
        this.justificativaSemAtendimento = justificativaSemAtendimento;
    }

    public List<LinhaFicha> getLinhas() {
        return linhas;
    }

    public void setLinhas(List<LinhaFicha> linhas) {
        this.linhas = linhas;
    }

}
