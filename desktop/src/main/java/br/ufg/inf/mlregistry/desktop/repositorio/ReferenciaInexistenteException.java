package br.ufg.inf.mlregistry.desktop.repositorio;

/**
 * A gravação aponta para um registro que não existe mais (chave estrangeira violada ao gravar).
 */
public class ReferenciaInexistenteException extends RuntimeException {

    public ReferenciaInexistenteException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
