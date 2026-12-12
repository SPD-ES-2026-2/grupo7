package br.ufg.inf.mlregistry.integrador;

import br.ufg.inf.mlregistry.comum.Estagio;
import java.util.Objects;

/**
 * Versão criada no catálogo para um evento de promoção.
 *
 * @param id      id da versão na API
 * @param numero  número da versão dentro do modelo
 * @param estagio estágio da versão no catálogo
 */
public record VersaoRegistrada(String id, int numero, Estagio estagio) {

    public VersaoRegistrada {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(estagio, "estagio");
    }
}
