package br.ufrn.imd.sepa.entity;

import jakarta.persistence.*;
import java.util.UUID;

/** Projeto ao qual uma atividade coletiva pertence. Projeto próprio do SEPA fica fora do relatório do Interações. */
@Entity
public class Projeto {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 150)
    private String nome;

    @Column(nullable = false)
    private Boolean proprio;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public Boolean getProprio() {
        return proprio;
    }

    public void setProprio(Boolean proprio) {
        this.proprio = proprio;
    }
}
