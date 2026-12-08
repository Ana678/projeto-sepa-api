package br.ufrn.imd.sepa.entity;

import br.ufrn.imd.sepa.enums.CategoriaAtividade;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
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

    @ManyToOne
    @JoinColumn(name = "projeto_id")
    private Projeto projeto;

    @ManyToOne
    @JoinColumn(name = "supervisor_id")
    private Pessoa supervisor;

    @Column(nullable = false)
    private Integer participacoes;

    @Column(nullable = false)
    private Boolean noEspacoSEPA;

    /** Onde foi, quando fora do SEPA (escola, praça, outro setor da UFRN...). */
    @Column(length = 150)
    private String local;

    /** Atuantes presentes, nas supervisões. */
    @ManyToMany
    @JoinTable(name = "atividade_presente", joinColumns = @JoinColumn(name = "atividade_id"),
            inverseJoinColumns = @JoinColumn(name = "pessoa_id"))
    private Set<Pessoa> presentes = new HashSet<>();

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

    public Projeto getProjeto() {
        return projeto;
    }

    public void setProjeto(Projeto projeto) {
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

    public String getLocal() {
        return local;
    }

    public void setLocal(String local) {
        this.local = local;
    }

    public Set<Pessoa> getPresentes() {
        return presentes;
    }

    public void setPresentes(Set<Pessoa> presentes) {
        this.presentes = presentes;
    }
}
