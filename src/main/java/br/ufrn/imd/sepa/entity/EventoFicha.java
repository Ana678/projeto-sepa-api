package br.ufrn.imd.sepa.entity;

import br.ufrn.imd.sepa.enums.TipoEventoFicha;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
public class EventoFicha {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "ficha_id", nullable = false)
    private FichaMensal ficha;

    @ManyToOne(optional = false)
    @JoinColumn(name = "autor_id", nullable = false)
    private Pessoa autor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoEventoFicha tipo;

    @Column(length = 2000)
    private String descricao;

    @Column(nullable = false, updatable = false)
    private LocalDateTime ocorridoEm;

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

    public FichaMensal getFicha() {
        return ficha;
    }

    public void setFicha(FichaMensal ficha) {
        this.ficha = ficha;
    }

    public Pessoa getAutor() {
        return autor;
    }

    public void setAutor(Pessoa autor) {
        this.autor = autor;
    }

    public TipoEventoFicha getTipo() {
        return tipo;
    }

    public void setTipo(TipoEventoFicha tipo) {
        this.tipo = tipo;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public LocalDateTime getOcorridoEm() {
        return ocorridoEm;
    }

    public void setOcorridoEm(LocalDateTime ocorridoEm) {
        this.ocorridoEm = ocorridoEm;
    }

}
