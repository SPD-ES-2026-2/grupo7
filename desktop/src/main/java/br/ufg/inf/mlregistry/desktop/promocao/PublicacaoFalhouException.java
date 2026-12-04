package br.ufg.inf.mlregistry.desktop.promocao;

/**
 * Indica que o evento não chegou ao Redis. A promoção já gravada continua PENDENTE.
 */
public class PublicacaoFalhouException extends RuntimeException {

    public PublicacaoFalhouException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
