package br.ufrn.imd.sepa.entity;

import jakarta.persistence.*;
import java.util.*;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"pessoa_id", "ano"}))
public class HistoricoNadaConsta {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "pessoa_id", nullable = false)
    private Pessoa pessoa;

    @Column(nullable = false)
    private Integer ano;

    @Column(nullable = false)
    private Boolean inseridoSipac;

    @OneToMany(mappedBy = "historico", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<HistoricoVinculoNadaConsta> vinculos;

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

    public Integer getAno() {
        return ano;
    }

    public void setAno(Integer ano) {
        this.ano = ano;
    }

    public Boolean getInseridoSipac() {
        return inseridoSipac;
    }

    public void setInseridoSipac(Boolean inseridoSipac) {
        this.inseridoSipac = inseridoSipac;
    }

    public List<HistoricoVinculoNadaConsta> getVinculos() {
        return vinculos;
    }

    public void setVinculos(List<HistoricoVinculoNadaConsta> vinculos) {
        this.vinculos = vinculos;
    }

}
