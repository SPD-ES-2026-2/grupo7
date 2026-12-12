package br.ufg.inf.mlregistry.desktop.promocao;

/**
 * A API de catálogo não respondeu, ou respondeu com erro.
 */
public class CatalogoIndisponivelException extends RuntimeException {

    public CatalogoIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
