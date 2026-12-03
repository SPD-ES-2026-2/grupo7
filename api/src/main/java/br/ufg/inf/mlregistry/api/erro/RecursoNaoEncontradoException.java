package br.ufg.inf.mlregistry.api.erro;

/**
 * O recurso pedido (ou referenciado na requisição) não existe. Vira HTTP 404.
 */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
