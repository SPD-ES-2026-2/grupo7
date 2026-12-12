package br.ufg.inf.mlregistry.desktop.promocao;

import br.ufg.inf.mlregistry.comum.EventoVersaoRegistrada;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.SocketOptions;
import io.lettuce.core.pubsub.RedisPubSubAdapter;
import io.lettuce.core.pubsub.StatefulRedisPubSubConnection;
import java.time.Duration;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Assina o canal {@value EventoVersaoRegistrada#CANAL}, por onde o integrador devolve as versões
 * registradas. Se a conexão cair, o Lettuce reconecta e assina de novo sozinho.
 */
public final class AssinanteRetorno implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(AssinanteRetorno.class.getName());
    private static final Duration ESPERA_PELA_CONEXAO = Duration.ofSeconds(2);
    private static final Duration ESPERA_PELO_COMANDO = Duration.ofSeconds(3);

    private final RedisClient cliente;
    private final StatefulRedisPubSubConnection<String, String> conexao;

    private AssinanteRetorno(RedisClient cliente, StatefulRedisPubSubConnection<String, String> conexao) {
        this.cliente = cliente;
        this.conexao = conexao;
    }

    /**
     * @param uri       endereço do Redis, como {@code redis://localhost:6379}
     * @param aoReceber chamado na thread do Lettuce com o JSON de cada retorno
     * @throws io.lettuce.core.RedisException se o Redis não responder
     */
    public static AssinanteRetorno assinar(String uri, Consumer<String> aoReceber) {
        RedisURI endereco = RedisURI.create(uri);
        endereco.setTimeout(ESPERA_PELO_COMANDO);
        RedisClient cliente = RedisClient.create(endereco);
        cliente.setOptions(ClientOptions.builder()
                .socketOptions(SocketOptions.builder().connectTimeout(ESPERA_PELA_CONEXAO).build())
                .build());
        try {
            StatefulRedisPubSubConnection<String, String> conexao = cliente.connectPubSub();
            conexao.addListener(new RedisPubSubAdapter<>() {
                @Override
                public void message(String canal, String mensagem) {
                    try {
                        aoReceber.accept(mensagem);
                    } catch (RuntimeException e) {
                        // Um retorno que falha não pode parar a entrega dos próximos.
                        LOG.log(Level.WARNING, "Falha ao aplicar um retorno do canal " + canal, e);
                    }
                }
            });
            conexao.sync().subscribe(EventoVersaoRegistrada.CANAL);
            return new AssinanteRetorno(cliente, conexao);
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
