package br.ufg.inf.mlregistry.desktop.modelo;

import br.ufg.inf.mlregistry.comum.PapelDataset;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
 * Dataset usado por uma execução, com o papel que ele teve (treino, validação ou teste).
 * Apagar a execução apaga o vínculo; apagar um dataset ainda vinculado é recusado pelo banco.
 */
@Entity
@Table(name = "execucao_dataset")
public class ExecucaoDataset {

    // O SQLite exige INTEGER (e não BIGINT) para a chave com AUTOINCREMENT; o Java continua com Long.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JdbcTypeCode(SqlTypes.INTEGER)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "execucao_id", nullable = false)
    private Execucao execucao;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "dataset_id", nullable = false)
    private Dataset dataset;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PapelDataset papel;

    /** Exigido pelo JPA. */
    protected ExecucaoDataset() {
    }

    public ExecucaoDataset(Execucao execucao, Dataset dataset, PapelDataset papel) {
        this.execucao = Objects.requireNonNull(execucao, "execucao");
        this.dataset = Objects.requireNonNull(dataset, "dataset");
        this.papel = Objects.requireNonNull(papel, "papel");
    }

    public Long getId() {
        return id;
    }

    public Execucao getExecucao() {
        return execucao;
    }

    public Dataset getDataset() {
        return dataset;
    }

    public PapelDataset getPapel() {
        return papel;
    }
}
