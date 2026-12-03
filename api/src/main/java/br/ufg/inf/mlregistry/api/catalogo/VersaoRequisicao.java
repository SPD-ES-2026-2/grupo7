package br.ufg.inf.mlregistry.api.catalogo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;

/**
 * Dados de entrada para criar uma versão. O número e o estágio inicial (NENHUM) são definidos pela API.
 */
public record VersaoRequisicao(
        @NotBlank @Size(max = 500) String artefatoUri,
        Map<@NotBlank String, @NotNull Double> metricasResumo,
        Map<@NotBlank String, @NotNull String> parametros,
        List<@NotNull @Valid DatasetUsado> datasets,
        @Valid OrigemRequisicao origem) {
}
