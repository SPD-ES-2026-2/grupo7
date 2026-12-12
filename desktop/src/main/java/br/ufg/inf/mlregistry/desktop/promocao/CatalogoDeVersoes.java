package br.ufg.inf.mlregistry.desktop.promocao;

import java.util.List;

/**
 * Consulta ao catálogo das versões que vieram das execuções de uma instalação.
 */
public interface CatalogoDeVersoes {

    /**
     * @throws CatalogoIndisponivelException se a API não responder ou responder com erro
     */
    List<VersaoNoCatalogo> daInstalacao(String instalacaoId);
}
