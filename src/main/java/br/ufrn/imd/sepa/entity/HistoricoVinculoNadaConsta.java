package br.ufrn.imd.sepa.entity;

import jakarta.persistence.*;
import java.util.*;

@Entity
public class HistoricoVinculoNadaConsta {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "historico_id", nullable = false)
    private HistoricoNadaConsta historico;

    @ManyToOne(optional = false)
    @JoinColumn(name = "vinculo_id", nullable = false)
    private Vinculo vinculo;

    @OneToMany(mappedBy = "historicoVinculo", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PendenciaNadaConsta> pendencias;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public HistoricoNadaConsta getHistorico() {
        return historico;
    }

    public void setHistorico(HistoricoNadaConsta historico) {
        this.historico = historico;
    }

    public Vinculo getVinculo() {
        return vinculo;
    }

    public void setVinculo(Vinculo vinculo) {
        this.vinculo = vinculo;
    }

    public List<PendenciaNadaConsta> getPendencias() {
        return pendencias;
    }

    public void setPendencias(List<PendenciaNadaConsta> pendencias) {
        this.pendencias = pendencias;
    }

}
