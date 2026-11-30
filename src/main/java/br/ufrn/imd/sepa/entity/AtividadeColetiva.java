package br.ufrn.imd.sepa.entity;

import br.ufrn.imd.sepa.enums.CategoriaAtividade;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

@Entity
public class AtividadeColetiva {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private LocalDate data;

    @Column(nullable = false, length = 180)
    private String titulo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CategoriaAtividade categoria;

    @Column(length = 150)
    private String projeto;

    @ManyToOne
    @JoinColumn(name = "supervisor_id")
    private Pessoa supervisor;

    @Column(nullable = false)
    private Integer participacoes;

    @Column(nullable = false)
    private Boolean noEspacoSEPA;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public LocalDate getData() {
        return data;
    }

    public void setData(LocalDate data) {
        this.data = data;
    }

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public CategoriaAtividade getCategoria() {
        return categoria;
    }

    public void setCategoria(CategoriaAtividade categoria) {
        this.categoria = categoria;
    }

    public String getProjeto() {
        return projeto;
    }

    public void setProjeto(String projeto) {
        this.projeto = projeto;
    }

    public Pessoa getSupervisor() {
        return supervisor;
    }

    public void setSupervisor(Pessoa supervisor) {
        this.supervisor = supervisor;
    }

    public Integer getParticipacoes() {
        return participacoes;
    }

    public void setParticipacoes(Integer participacoes) {
        this.participacoes = participacoes;
    }

    public Boolean getNoEspacoSEPA() {
        return noEspacoSEPA;
    }

    public void setNoEspacoSEPA(Boolean noEspacoSEPA) {
        this.noEspacoSEPA = noEspacoSEPA;
    }

}
