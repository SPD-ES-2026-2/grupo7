package br.ufg.inf.mlregistry.api.catalogo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Dados de entrada para cadastrar um dataset. O número de linhas é opcional, como no desktop.
 */
public record DatasetRequisicao(
        @NotBlank @Size(max = 100) String nome,
        @NotBlank @Size(max = 50) String versao,
        @NotBlank @Size(max = 500) String caminho,
        @PositiveOrZero Long numLinhas,
        @NotNull @Pattern(regexp = SHA256_HEX, message = SHA256_MENSAGEM) String hashSha256) {

    static final String SHA256_HEX = "[0-9a-f]{64}";
    static final String SHA256_MENSAGEM = "deve ter 64 caracteres hexadecimais minúsculos (SHA-256)";
}
