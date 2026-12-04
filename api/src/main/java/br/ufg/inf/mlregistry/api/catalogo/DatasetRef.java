package br.ufg.inf.mlregistry.api.catalogo;

import br.ufg.inf.mlregistry.comum.PapelDataset;
import java.util.Objects;

/**
 * Cópia imutável, embutida na versão, do dataset usado no treino. Se o dataset ganhar uma versão
 * nova, a versão do modelo continua apontando para os dados com que foi treinada.
 *
 * @param id id do documento na coleção {@code datasets}
 */
public record DatasetRef(String id, String nome, String versao, String hashSha256, PapelDataset papel) {

    public DatasetRef {
        Objects.requireNonNull(hashSha256, "hashSha256");
        Objects.requireNonNull(papel, "papel");
    }
}
