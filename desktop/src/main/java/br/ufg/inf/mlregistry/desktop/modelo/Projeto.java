package br.ufg.inf.mlregistry.desktop.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Projeto de ciência de dados, que agrupa experimentos.
 */
@Entity
@Table(name = "projeto")
public class Projeto {

    // O SQLite exige INTEGER (e não BIGINT) para a chave com AUTOINCREMENT; o Java continua com Long.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JdbcTypeCode(SqlTypes.INTEGER)
    private Long id;

    @Column(nullable = false, unique = true)
    private String nome;

    private String descricao;

    @Convert(converter = ConversorDataHora.class)
    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;

    /** Exigido pelo JPA. */
    protected Projeto() {
    }

    public Projeto(String nome, String descricao, LocalDateTime criadoEm) {
        this.nome = Objects.requireNonNull(nome, "nome");
        this.descricao = descricao;
        this.criadoEm = Objects.requireNonNull(criadoEm, "criadoEm");
    }

    /** Troca o nome e a descrição; a unicidade do nome é conferida pelo banco ao gravar. */
    public void alterar(String novoNome, String novaDescricao) {
        this.nome = Objects.requireNonNull(novoNome, "nome");
        this.descricao = novaDescricao;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getDescricao() {
        return descricao;
    }

    public LocalDateTime getCriadoEm() {
        return criadoEm;
    }
}
