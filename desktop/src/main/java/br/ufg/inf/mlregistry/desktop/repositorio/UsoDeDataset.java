package br.ufg.inf.mlregistry.desktop.repositorio;

import br.ufg.inf.mlregistry.comum.PapelDataset;
import java.util.Objects;

/**
 * Dataset usado numa execução, com o papel que teve no treino.
 */
public record UsoDeDataset(Long datasetId, PapelDataset papel) {

    public UsoDeDataset {
        Objects.requireNonNull(datasetId, "datasetId");
        Objects.requireNonNull(papel, "papel");
    }
}
