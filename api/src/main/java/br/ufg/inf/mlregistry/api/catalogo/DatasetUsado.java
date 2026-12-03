package br.ufg.inf.mlregistry.api.catalogo;

import br.ufg.inf.mlregistry.comum.PapelDataset;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Dataset usado por uma versão, identificado pelo hash. A API busca o dataset no catálogo e embute
 * uma cópia dos dados dele na versão.
 */
public record DatasetUsado(
        @NotNull @Pattern(regexp = DatasetRequisicao.SHA256_HEX, message = DatasetRequisicao.SHA256_MENSAGEM)
        String hashSha256,
        @NotNull PapelDataset papel) {
}
