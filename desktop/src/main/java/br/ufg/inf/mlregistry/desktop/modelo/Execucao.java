package br.ufg.inf.mlregistry.desktop.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Execução de treino de um experimento. Parâmetros, métricas e datasets usados ficam nas tabelas
 * {@code parametro}, {@code metrica} e {@code execucao_dataset}.
 */
@Entity
@Table(name = "execucao")
public class Execucao {

    // O SQLite exige INTEGER (e não BIGINT) para a chave com AUTOINCREMENT; o Java continua com Long.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JdbcTypeCode(SqlTypes.INTEGER)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "experimento_id", nullable = false)
    private Experimento experimento;

    @Column(nullable = false)
    private String algoritmo;

    @Column(nullable = false)
    private String status;

    @Convert(converter = ConversorDataHora.class)
    private LocalDateTime inicio;

    @Convert(converter = ConversorDataHora.class)
    private LocalDateTime fim;

    @Column(name = "artefato_uri")
    private String artefatoUri;

    /** Exigido pelo JPA. */
    protected Execucao() {
    }

    public Execucao(Experimento experimento, String algoritmo, String status, LocalDateTime inicio,
            LocalDateTime fim, String artefatoUri) {
        this.experimento = Objects.requireNonNull(experimento, "experimento");
        this.algoritmo = Objects.requireNonNull(algoritmo, "algoritmo");
        this.status = Objects.requireNonNull(status, "status");
        this.inicio = inicio;
        this.fim = fim;
        this.artefatoUri = artefatoUri;
    }

    /** Troca os dados da execução; parâmetros, métricas e datasets são trocados pelo repositório. */
    public void alterar(Experimento novoExperimento, String novoAlgoritmo, String novoStatus,
            LocalDateTime novoInicio, LocalDateTime novoFim, String novoArtefatoUri) {
        this.experimento = Objects.requireNonNull(novoExperimento, "experimento");
        this.algoritmo = Objects.requireNonNull(novoAlgoritmo, "algoritmo");
        this.status = Objects.requireNonNull(novoStatus, "status");
        this.inicio = novoInicio;
        this.fim = novoFim;
        this.artefatoUri = novoArtefatoUri;
    }

    public Long getId() {
        return id;
    }

    public Experimento getExperimento() {
        return experimento;
    }

    public String getAlgoritmo() {
        return algoritmo;
    }

    public String getStatus() {
        return status;
    }

    public LocalDateTime getInicio() {
        return inicio;
    }

    public LocalDateTime getFim() {
        return fim;
    }

    public String getArtefatoUri() {
        return artefatoUri;
    }
}
