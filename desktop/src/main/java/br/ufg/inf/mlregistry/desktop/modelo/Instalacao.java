package br.ufg.inf.mlregistry.desktop.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Identifica esta cópia do desktop. O UUID vai em cada evento, junto com o id da execução, porque
 * o id da execução só é único dentro de um banco SQLite.
 */
@Entity
@Table(name = "instalacao")
public class Instalacao {

    @Id
    private String id;

    @Convert(converter = ConversorDataHora.class)
    @Column(name = "criada_em", nullable = false)
    private LocalDateTime criadaEm;

    /** Exigido pelo JPA. */
    protected Instalacao() {
    }

    public Instalacao(String id, LocalDateTime criadaEm) {
        this.id = Objects.requireNonNull(id, "id");
        this.criadaEm = Objects.requireNonNull(criadaEm, "criadaEm");
    }

    public String getId() {
        return id;
    }

    public LocalDateTime getCriadaEm() {
        return criadaEm;
    }
}
