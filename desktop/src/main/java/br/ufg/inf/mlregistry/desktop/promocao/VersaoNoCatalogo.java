package br.ufg.inf.mlregistry.desktop.promocao;

import br.ufg.inf.mlregistry.comum.Estagio;

/**
 * Versão do catálogo que veio de uma execução desta instalação.
 */
public record VersaoNoCatalogo(String id, long execucaoId, int numero, Estagio estagio) {
}
