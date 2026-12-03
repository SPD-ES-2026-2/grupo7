package br.ufg.inf.mlregistry.api.catalogo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Execução do desktop que gerou a versão. Opcional: uma versão cadastrada direto na API não tem origem.
 */
public record OrigemRequisicao(
        @NotBlank @Size(max = 100) String instalacaoId,
        @NotNull @Positive Long execucaoId,
        @Size(max = 100) String eventoId) {

    Origem paraOrigem() {
        return new Origem(instalacaoId, execucaoId, eventoId);
    }
}
