package br.ufg.inf.mlregistry.desktop.repositorio;

/**
 * A alteração é de um registro que já foi removido.
 */
public class RegistroInexistenteException extends RuntimeException {

    public RegistroInexistenteException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
