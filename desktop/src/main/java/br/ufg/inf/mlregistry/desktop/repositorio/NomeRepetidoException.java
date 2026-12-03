package br.ufg.inf.mlregistry.desktop.repositorio;

/**
 * Indica que já existe um registro com o mesmo nome.
 */
public class NomeRepetidoException extends RegistroRepetidoException {

    public NomeRepetidoException(String nome, Throwable causa) {
        super("Já existe um registro com o nome \"" + nome + "\"", causa);
    }
}
