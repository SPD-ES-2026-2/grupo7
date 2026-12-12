package br.ufg.inf.mlregistry.integrador;

import br.ufg.inf.mlregistry.comum.EventoVersaoRegistrada;

/**
 * Avisa o desktop de que a execução promovida virou versão no catálogo.
 */
public interface RetornoAoDesktop {

    /**
     * @throws RuntimeException se o aviso não puder ser publicado
     */
    void devolver(EventoVersaoRegistrada evento);
}
