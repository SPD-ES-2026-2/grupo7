package br.ufg.inf.mlregistry.integrador;

/**
 * A API de catálogo respondeu com um código de erro (4xx ou 5xx).
 */
public class RespostaDeErroException extends RuntimeException {

    private final int status;

    /**
     * @param requisicao método e caminho, como {@code POST /datasets}
     * @param status     código HTTP da resposta
     * @param detalhe    o {@code detail} do {@code application/problem+json}, ou o corpo da resposta
     */
    public RespostaDeErroException(String requisicao, int status, String detalhe) {
        super(requisicao + " respondeu " + status + (detalhe.isBlank() ? "" : ": " + detalhe));
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
