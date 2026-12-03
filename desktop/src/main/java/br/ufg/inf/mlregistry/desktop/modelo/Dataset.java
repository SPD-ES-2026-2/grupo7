package br.ufg.inf.mlregistry.desktop.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Arquivo de dados (Parquet) usado em treinos. O hash SHA-256 identifica o conteúdo; o par
 * nome e versão também é único.
 */
@Entity
@Table(name = "dataset")
public class Dataset {

    // O SQLite exige INTEGER (e não BIGINT) para a chave com AUTOINCREMENT; o Java continua com Long.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JdbcTypeCode(SqlTypes.INTEGER)
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false)
    private String versao;

    @Column(nullable = false)
    private String caminho;

    @Column(name = "num_linhas")
    private Long numLinhas;

    @Column(name = "hash_sha256", nullable = false, unique = true)
    private String hashSha256;

    /** Exigido pelo JPA. */
    protected Dataset() {
    }

    /**
     * @param numLinhas pode ser nulo quando o número de linhas não é conhecido
     */
    public Dataset(String nome, String versao, String caminho, Long numLinhas, String hashSha256) {
        this.nome = Objects.requireNonNull(nome, "nome");
        this.versao = Objects.requireNonNull(versao, "versao");
        this.caminho = Objects.requireNonNull(caminho, "caminho");
        this.numLinhas = numLinhas;
        this.hashSha256 = Objects.requireNonNull(hashSha256, "hashSha256");
    }

    /** Troca os dados do dataset; o hash só muda quando outro arquivo é escolhido. */
    public void alterar(String novoNome, String novaVersao, String novoCaminho, Long novoNumLinhas,
            String novoHashSha256) {
        this.nome = Objects.requireNonNull(novoNome, "nome");
        this.versao = Objects.requireNonNull(novaVersao, "versao");
        this.caminho = Objects.requireNonNull(novoCaminho, "caminho");
        this.numLinhas = novoNumLinhas;
        this.hashSha256 = Objects.requireNonNull(novoHashSha256, "hashSha256");
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getVersao() {
        return versao;
    }

    public String getCaminho() {
        return caminho;
    }

    public Long getNumLinhas() {
        return numLinhas;
    }

    public String getHashSha256() {
        return hashSha256;
    }
}
