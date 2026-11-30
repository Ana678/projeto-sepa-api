package br.ufrn.imd.sepa.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"linha_ficha_id", "data"}))
public class SessaoFicha {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "linha_ficha_id", nullable = false)
    private LinhaFicha linhaFicha;

    @Column(nullable = false)
    private LocalDate data;

    @OneToOne(mappedBy = "sessao", cascade = CascadeType.ALL, orphanRemoval = true)
    private Prontuario prontuario;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public LinhaFicha getLinhaFicha() {
        return linhaFicha;
    }

    public void setLinhaFicha(LinhaFicha linhaFicha) {
        this.linhaFicha = linhaFicha;
    }

    public LocalDate getData() {
        return data;
    }

    public void setData(LocalDate data) {
        this.data = data;
    }

    public Prontuario getProntuario() {
        return prontuario;
    }

    public void setProntuario(Prontuario prontuario) {
        this.prontuario = prontuario;
    }

}
