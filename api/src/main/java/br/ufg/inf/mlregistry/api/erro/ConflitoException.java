package br.ufg.inf.mlregistry.api.erro;

/**
 * A requisição repete um dado que precisa ser único no catálogo. Vira HTTP 409.
 */
public class ConflitoException extends RuntimeException {

    public ConflitoException(String mensagem) {
        super(mensagem);
    }
}
