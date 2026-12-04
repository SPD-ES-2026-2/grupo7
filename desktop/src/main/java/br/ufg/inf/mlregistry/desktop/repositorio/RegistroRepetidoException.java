package br.ufg.inf.mlregistry.desktop.repositorio;

/**
 * A gravação repetiria um valor que precisa ser único (restrição UNIQUE do SQLite).
 */
public class RegistroRepetidoException extends RuntimeException {

    public RegistroRepetidoException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
