package br.ufg.inf.mlregistry.integrador;

/**
 * A API de catálogo não respondeu: recusou a conexão, demorou mais que o limite ou a
 * comunicação caiu no meio.
 */
public class ApiForaDoArException extends RuntimeException {

    public ApiForaDoArException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
