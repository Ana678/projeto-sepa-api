package br.ufrn.imd.sepa.entity;

import br.ufrn.imd.sepa.enums.SituacaoMes;
import jakarta.persistence.*;
import java.util.*;

@Entity
public class LinhaFicha {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "ficha_id", nullable = false)
    private FichaMensal ficha;

    @ManyToOne(optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private UsuarioAtendido usuario;

    @ManyToOne(optional = false)
    @JoinColumn(name = "modalidade_id", nullable = false)
    private Modalidade modalidade;

    @Enumerated(EnumType.STRING)
    @Column(length = 40)
    private SituacaoMes situacao;

    @Column(length = 2000)
    private String observacao;

    @OneToMany(mappedBy = "linhaFicha", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SessaoFicha> sessoes;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public FichaMensal getFicha() {
        return ficha;
    }

    public void setFicha(FichaMensal ficha) {
        this.ficha = ficha;
    }

    public UsuarioAtendido getUsuario() {
        return usuario;
    }

    public void setUsuario(UsuarioAtendido usuario) {
        this.usuario = usuario;
    }

    public Modalidade getModalidade() {
        return modalidade;
    }

    public void setModalidade(Modalidade modalidade) {
        this.modalidade = modalidade;
    }

    public SituacaoMes getSituacao() {
        return situacao;
    }

    public void setSituacao(SituacaoMes situacao) {
        this.situacao = situacao;
    }

    public String getObservacao() {
        return observacao;
    }

    public void setObservacao(String observacao) {
        this.observacao = observacao;
    }

    public List<SessaoFicha> getSessoes() {
        return sessoes;
    }

    public void setSessoes(List<SessaoFicha> sessoes) {
        this.sessoes = sessoes;
    }

}
