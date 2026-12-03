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
 * Experimento de um projeto, que agrupa execuções de treino.
 */
@Entity
@Table(name = "experimento")
public class Experimento {

    // O SQLite exige INTEGER (e não BIGINT) para a chave com AUTOINCREMENT; o Java continua com Long.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JdbcTypeCode(SqlTypes.INTEGER)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "projeto_id", nullable = false)
    private Projeto projeto;

    @Column(nullable = false)
    private String nome;

    private String descricao;

    /** Exigido pelo JPA. */
    protected Experimento() {
    }

    public Experimento(Projeto projeto, String nome, String descricao) {
        this.projeto = Objects.requireNonNull(projeto, "projeto");
        this.nome = Objects.requireNonNull(nome, "nome");
        this.descricao = descricao;
    }

    /** Troca o projeto, o nome e a descrição; a unicidade do nome no projeto é conferida pelo banco. */
    public void alterar(Projeto novoProjeto, String novoNome, String novaDescricao) {
        this.projeto = Objects.requireNonNull(novoProjeto, "projeto");
        this.nome = Objects.requireNonNull(novoNome, "nome");
        this.descricao = novaDescricao;
    }

    public Long getId() {
        return id;
    }

    public Projeto getProjeto() {
        return projeto;
    }

    public String getNome() {
        return nome;
    }

    public String getDescricao() {
        return descricao;
    }
}
