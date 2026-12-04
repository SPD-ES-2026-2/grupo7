package br.ufg.inf.mlregistry.integrador;

import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import io.lettuce.core.RedisClient;
import io.lettuce.core.pubsub.RedisPubSubAdapter;
import io.lettuce.core.pubsub.StatefulRedisPubSubConnection;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Assina o canal {@value EventoVersaoPromovida#CANAL} do Redis com o Lettuce e entrega cada
 * mensagem recebida. Se a conexão cair, o Lettuce reconecta e refaz a assinatura sozinho.
 */
public final class AssinanteRedis implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(AssinanteRedis.class);

    private final RedisClient cliente;
    private final StatefulRedisPubSubConnection<String, String> conexao;

    private AssinanteRedis(RedisClient cliente, StatefulRedisPubSubConnection<String, String> conexao) {
        this.cliente = cliente;
        this.conexao = conexao;
    }

    /**
     * Conecta e assina o canal. Quando este método volta, o Redis já conta este assinante.
     *
     * @param uri       endereço do Redis, como {@code redis://localhost:6379}
     * @param aoReceber chamado na thread do Lettuce para cada mensagem do canal
     * @throws io.lettuce.core.RedisException se o Redis não responder
     */
    public static AssinanteRedis assinar(String uri, Consumer<String> aoReceber) {
        RedisClient cliente = RedisClient.create(uri);
        try {
            StatefulRedisPubSubConnection<String, String> conexao = cliente.connectPubSub();
            conexao.addListener(new RedisPubSubAdapter<>() {
                @Override
                public void message(String canal, String mensagem) {
                    try {
                        aoReceber.accept(mensagem);
                    } catch (RuntimeException e) {
                        // Uma mensagem que falha não pode parar a entrega das próximas.
                        LOG.error("Falha ao processar uma mensagem do canal {}", canal, e);
                    }
                }
            });
            conexao.sync().subscribe(EventoVersaoPromovida.CANAL);
            return new AssinanteRedis(cliente, conexao);
        } catch (RuntimeException e) {
            cliente.shutdown();
            throw e;
        }
    }

    @Override
    public void close() {
        conexao.close();
        cliente.shutdown();
    }
}
