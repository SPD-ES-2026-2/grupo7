package br.ufg.inf.mlregistry.integrador;

/**
 * Destino dos eventos que a rota não conseguiu registrar (fila de mensagens com erro, seção 4.6).
 */
public interface FilaDeErros {

    /**
     * @throws RuntimeException se a fila não puder ser gravada
     */
    void guardar(EntradaDaFilaDeErros entrada);
}
