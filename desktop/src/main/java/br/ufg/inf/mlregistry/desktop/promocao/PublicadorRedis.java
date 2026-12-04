package br.ufg.inf.mlregistry.desktop.promocao;

import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisException;
import io.lettuce.core.RedisURI;
import io.lettuce.core.SocketOptions;
import io.lettuce.core.api.StatefulRedisConnection;
import java.time.Duration;

/**
 * Publica os eventos no canal {@value EventoVersaoPromovida#CANAL} do Redis, com o Lettuce. A
 * conexão é aberta na primeira publicação e reaproveitada nas seguintes. As esperas são curtas
 * para que, com o Redis fora do ar, a promoção fique PENDENTE em poucos segundos.
 */
public final class PublicadorRedis implements PublicadorEventos, AutoCloseable {

    private static final Duration ESPERA_PELA_CONEXAO = Duration.ofSeconds(2);
    private static final Duration ESPERA_PELO_COMANDO = Duration.ofSeconds(3);

    private final RedisClient cliente;
    private final String endereco;
    private StatefulRedisConnection<String, String> conexao;

    /**
     * @param uri endereço do Redis, como {@code redis://localhost:6379}
     */
    public PublicadorRedis(String uri) {
        RedisURI redisUri = RedisURI.create(uri);
        redisUri.setTimeout(ESPERA_PELO_COMANDO);
        endereco = redisUri.getHost() + ":" + redisUri.getPort();
        cliente = RedisClient.create(redisUri);
        cliente.setOptions(ClientOptions.builder()
                .socketOptions(SocketOptions.builder().connectTimeout(ESPERA_PELA_CONEXAO).build())
                // Sem conexão, o comando falha na hora, em vez de esperar numa fila pela reconexão.
                .disconnectedBehavior(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS)
                .build());
    }

    @Override
    public synchronized long publicar(String eventoJson) {
        try {
            if (conexao == null) {
                conexao = cliente.connect();
            }
            return conexao.sync().publish(EventoVersaoPromovida.CANAL, eventoJson);
        } catch (RedisException e) {
            throw new PublicacaoFalhouException("O Redis em " + endereco + " não respondeu", e);
        }
    }

    @Override
    public synchronized void close() {
        if (conexao != null) {
            conexao.close();
        }
        cliente.shutdown();
    }
}
