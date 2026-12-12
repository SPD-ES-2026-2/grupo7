package br.ufg.inf.mlregistry.api.erro;

/**
 * Parâmetro de consulta presente, mas com valor que a operação não aceita. Vira 400.
 */
public class ParametroInvalidoException extends RuntimeException {

    public ParametroInvalidoException(String mensagem) {
        super(mensagem);
    }
}
