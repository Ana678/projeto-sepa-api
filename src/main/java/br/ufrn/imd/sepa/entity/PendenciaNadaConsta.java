package br.ufrn.imd.sepa.entity;

import br.ufrn.imd.sepa.enums.OrigemPendencia;
import br.ufrn.imd.sepa.enums.StatusPendencia;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

@Entity
public class PendenciaNadaConsta {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "historico_vinculo_id", nullable = false)
    private HistoricoVinculoNadaConsta historicoVinculo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrigemPendencia origem;

    @Column(nullable = false, length = 1000)
    private String descricao;

    private LocalDate referenciaFicha;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusPendencia status;

    private LocalDate resolvidaEm;

    @PrePersist
    protected void prePersist() {
        if (status == null) status = StatusPendencia.ABERTA;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public HistoricoVinculoNadaConsta getHistoricoVinculo() {
        return historicoVinculo;
    }

    public void setHistoricoVinculo(HistoricoVinculoNadaConsta historicoVinculo) {
        this.historicoVinculo = historicoVinculo;
    }

    public OrigemPendencia getOrigem() {
        return origem;
    }

    public void setOrigem(OrigemPendencia origem) {
        this.origem = origem;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public LocalDate getReferenciaFicha() {
        return referenciaFicha;
    }

    public void setReferenciaFicha(LocalDate referenciaFicha) {
        this.referenciaFicha = referenciaFicha;
    }

    public StatusPendencia getStatus() {
        return status;
    }

    public void setStatus(StatusPendencia status) {
        this.status = status;
    }

    public LocalDate getResolvidaEm() {
        return resolvidaEm;
    }

    public void setResolvidaEm(LocalDate resolvidaEm) {
        this.resolvidaEm = resolvidaEm;
    }

}
