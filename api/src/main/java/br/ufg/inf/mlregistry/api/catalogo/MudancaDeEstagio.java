package br.ufg.inf.mlregistry.api.catalogo;

import br.ufg.inf.mlregistry.comum.Estagio;
import jakarta.validation.constraints.NotNull;

/**
 * Estágio de destino de uma versão.
 */
public record MudancaDeEstagio(@NotNull Estagio estagio) {
}
