package br.ufg.inf.mlregistry.integrador;

import java.time.Instant;
import java.util.Objects;

/**
 * Evento que a rota não conseguiu registrar no catálogo, como fica guardado na fila de erros.
 *
 * @param mensagem   a mensagem original, como chegou do Redis, para ser reprocessada sem mudança
 * @param eventoId   id do evento, ou {@code null} se a falha veio antes de ler o evento
 * @param erro       mensagem da última falha
 * @param tentativas quantas vezes o passo que falhou foi tentado
 * @param falhouEm   instante em que o evento foi para a fila
 */
public record EntradaDaFilaDeErros(String mensagem, String eventoId, String erro, int tentativas, Instant falhouEm) {

    public EntradaDaFilaDeErros {
        Objects.requireNonNull(mensagem, "mensagem");
        Objects.requireNonNull(falhouEm, "falhouEm");
    }
}
