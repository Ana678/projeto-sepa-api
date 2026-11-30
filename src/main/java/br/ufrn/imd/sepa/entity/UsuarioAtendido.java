package br.ufrn.imd.sepa.entity;

import br.ufrn.imd.sepa.enums.VinculoUFRN;
import br.ufrn.imd.sepa.enums.Desfecho;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.*;

@Entity
public class UsuarioAtendido {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(optional = false)
    @JoinColumn(name = "pessoa_id", nullable = false, unique = true)
    private Pessoa pessoa;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private VinculoUFRN vinculoUFRN;

    @Column(length = 150)
    private String curso;

    private LocalDate primeiroAtendimento;

    @Enumerated(EnumType.STRING)
    @Column(length = 40)
    private Desfecho desfecho1;

    @Enumerated(EnumType.STRING)
    @Column(length = 40)
    private Desfecho desfecho2;

    @ManyToMany
    @JoinTable(name = "usuario_modalidade", joinColumns = @JoinColumn(name = "usuario_id"), inverseJoinColumns = @JoinColumn(name = "modalidade_id"))
    private Set<Modalidade> modalidades;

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

    public VinculoUFRN getVinculoUFRN() {
        return vinculoUFRN;
    }

    public void setVinculoUFRN(VinculoUFRN vinculoUFRN) {
        this.vinculoUFRN = vinculoUFRN;
    }

    public String getCurso() {
        return curso;
    }

    public void setCurso(String curso) {
        this.curso = curso;
    }

    public LocalDate getPrimeiroAtendimento() {
        return primeiroAtendimento;
    }

    public void setPrimeiroAtendimento(LocalDate primeiroAtendimento) {
        this.primeiroAtendimento = primeiroAtendimento;
    }

    public Desfecho getDesfecho1() {
        return desfecho1;
    }

    public void setDesfecho1(Desfecho desfecho1) {
        this.desfecho1 = desfecho1;
    }

    public Desfecho getDesfecho2() {
        return desfecho2;
    }

    public void setDesfecho2(Desfecho desfecho2) {
        this.desfecho2 = desfecho2;
    }

    public Set<Modalidade> getModalidades() {
        return modalidades;
    }

    public void setModalidades(Set<Modalidade> modalidades) {
        this.modalidades = modalidades;
    }

}
