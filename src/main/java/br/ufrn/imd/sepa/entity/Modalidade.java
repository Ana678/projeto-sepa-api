package br.ufrn.imd.sepa.entity;

import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import jakarta.persistence.*;
import java.util.UUID;

@Entity
public class Modalidade {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, unique = true, length = 40)
    private ModalidadeTipo tipo;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public ModalidadeTipo getTipo() {
        return tipo;
    }

    public void setTipo(ModalidadeTipo tipo) {
        this.tipo = tipo;
    }

}
