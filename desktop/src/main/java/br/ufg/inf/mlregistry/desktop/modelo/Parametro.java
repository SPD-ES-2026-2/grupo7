package br.ufg.inf.mlregistry.desktop.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Hiperparâmetro de uma execução, como texto ({@code max_depth = 6}). A chave é única na execução.
 */
@Entity
@Table(name = "parametro")
public class Parametro {

    // O SQLite exige INTEGER (e não BIGINT) para a chave com AUTOINCREMENT; o Java continua com Long.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JdbcTypeCode(SqlTypes.INTEGER)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "execucao_id", nullable = false)
    private Execucao execucao;

    @Column(nullable = false)
    private String chave;

    @Column(nullable = false)
    private String valor;

    /** Exigido pelo JPA. */
    protected Parametro() {
    }

    public Parametro(Execucao execucao, String chave, String valor) {
        this.execucao = Objects.requireNonNull(execucao, "execucao");
        this.chave = Objects.requireNonNull(chave, "chave");
        this.valor = Objects.requireNonNull(valor, "valor");
    }

    public Long getId() {
        return id;
    }

    public Execucao getExecucao() {
        return execucao;
    }

    public String getChave() {
        return chave;
    }

    public String getValor() {
        return valor;
    }
}
