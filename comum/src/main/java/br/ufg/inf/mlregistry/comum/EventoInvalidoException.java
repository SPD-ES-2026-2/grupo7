package br.ufg.inf.mlregistry.comum;

/**
 * Indica que um evento não pôde ser convertido de ou para JSON.
 */
public class EventoInvalidoException extends RuntimeException {

    public EventoInvalidoException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
