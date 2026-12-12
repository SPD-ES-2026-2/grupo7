package br.ufg.inf.mlregistry.integrador;

import br.ufg.inf.mlregistry.comum.EventoVersaoRegistrada;
import br.ufg.inf.mlregistry.comum.EventosJson;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;

/**
 * Publica o retorno no canal {@value EventoVersaoRegistrada#CANAL} do Redis. Ninguém ouvindo não é
 * erro: o desktop pode estar fechado e consulta a API ao abrir.
 */
public final class RetornoRedis implements RetornoAoDesktop, AutoCloseable {

    private final RedisClient cliente;
    private final StatefulRedisConnection<String, String> conexao;

    private RetornoRedis(RedisClient cliente, StatefulRedisConnection<String, String> conexao) {
        this.cliente = cliente;
        this.conexao = conexao;
    }

    /**
     * @param uri endereço do Redis, como {@code redis://localhost:6379}
     * @throws io.lettuce.core.RedisException se o Redis não responder
     */
    public static RetornoRedis conectar(String uri) {
        RedisClient cliente = RedisClient.create(uri);
        try {
            return new RetornoRedis(cliente, cliente.connect());
        } catch (RuntimeException e) {
            cliente.shutdown();
            throw e;
        }
    }

    @Override
    public void devolver(EventoVersaoRegistrada evento) {
        conexao.sync().publish(EventoVersaoRegistrada.CANAL, EventosJson.escrever(evento));
    }

    @Override
    public void close() {
        conexao.close();
        cliente.shutdown();
    }
}
