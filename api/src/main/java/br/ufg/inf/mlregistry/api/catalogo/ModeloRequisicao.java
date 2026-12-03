package br.ufg.inf.mlregistry.api.catalogo;

import br.ufg.inf.mlregistry.comum.TarefaML;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Dados de entrada para criar ou alterar um modelo.
 */
public record ModeloRequisicao(
        @NotBlank @Size(max = 100) String nome,
        @NotNull TarefaML tarefa,
        @Size(max = 500) String descricao,
        @Size(max = 100) String projeto) {
}
