package br.ufg.inf.mlregistry.desktop.controlador;

/**
 * Valor digitado num formulário que não pode ser gravado. A mensagem é mostrada como está.
 */
public class EntradaInvalidaException extends RuntimeException {

    public EntradaInvalidaException(String mensagem) {
        super(mensagem);
    }
}
