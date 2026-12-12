package br.ufg.inf.mlregistry.api.catalogo;

import java.util.Objects;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Dataset registrado no catálogo. O hash SHA-256 identifica o conteúdo do arquivo Parquet.
 *
 * @param numLinhas número de linhas do arquivo; {@code null} quando não foi informado
 */
@Document("datasets")
public record Dataset(
        @Id String id,
        String nome,
        String versao,
        String caminho,
        Long numLinhas,
        String hashSha256) {

    public Dataset {
        Objects.requireNonNull(nome, "nome");
        Objects.requireNonNull(versao, "versao");
        Objects.requireNonNull(hashSha256, "hashSha256");
    }

    /** Cria um dataset ainda sem id. */
    public static Dataset novo(String nome, String versao, String caminho, Long numLinhas, String hashSha256) {
        return new Dataset(null, nome, versao, caminho, numLinhas, hashSha256);
    }

    /** Usado pelo Spring Data para devolver o documento com o id gerado. */
    public Dataset withId(String novoId) {
        return new Dataset(novoId, nome, versao, caminho, numLinhas, hashSha256);
    }
}
