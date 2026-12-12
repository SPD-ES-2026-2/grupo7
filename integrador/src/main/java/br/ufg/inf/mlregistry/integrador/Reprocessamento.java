package br.ufg.inf.mlregistry.integrador;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Passa de novo pela rota os eventos da fila de erros, do mais antigo ao mais novo.
 *
 * <p>Só entram as entradas que estavam na fila no começo. Um evento que falha de novo volta para
 * o início da fila pela própria rota e não é tentado outra vez no mesmo comando. A entrada só sai
 * da fila depois de passar pela rota, então uma queda no meio repete o evento, em vez de perdê-lo.
 * Repetir não cria versão duplicada (F2).
 */
public final class Reprocessamento {

    private static final Logger LOG = LoggerFactory.getLogger(Reprocessamento.class);

    private final FilaDeErrosRedis fila;
    private final Consumer<String> rota;

    /**
     * @param rota entrega a mensagem à rota e só volta depois que ela terminou
     */
    public Reprocessamento(FilaDeErrosRedis fila, Consumer<String> rota) {
        this.fila = Objects.requireNonNull(fila, "fila");
        this.rota = Objects.requireNonNull(rota, "rota");
    }

    /** @return quantas entradas passaram pela rota */
    public int reprocessar() {
        long total = fila.tamanho();
        int feitas = 0;
        while (feitas < total) {
            Optional<EntradaDaFilaDeErros> entrada = fila.maisAntiga();
            if (entrada.isEmpty()) {
                break;
            }
            LOG.info("Reprocessando o evento {}, que falhou com: {}", entrada.get().eventoId(), entrada.get().erro());
            rota.accept(entrada.get().mensagem());
            fila.removerMaisAntiga();
            feitas++;
        }
        return feitas;
    }
}
