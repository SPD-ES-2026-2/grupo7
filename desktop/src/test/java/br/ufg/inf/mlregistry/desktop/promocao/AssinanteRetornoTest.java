package br.ufg.inf.mlregistry.desktop.promocao;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;

import br.ufg.inf.mlregistry.comum.EventoVersaoRegistrada;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Assinatura do canal de retorno contra um Redis de verdade, em container.
 */
@Testcontainers(disabledWithoutDocker = true)
class AssinanteRetornoTest {

    @Container
    private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7.4-alpine").withExposedPorts(6379);

    @Test
    void recebeORetornoEContinuaDepoisDeUmaFalha() throws InterruptedException {
        String uri = "redis://" + REDIS.getHost() + ":" + REDIS.getMappedPort(6379);
        BlockingQueue<String> recebidas = new LinkedBlockingQueue<>();
        RedisClient cliente = RedisClient.create(uri);
        try (AssinanteRetorno assinante = AssinanteRetorno.assinar(uri, json -> {
                    recebidas.add(json);
                    if (json.equals("primeiro")) {
                        throw new IllegalStateException("falha ao aplicar");
                    }
                });
                StatefulRedisConnection<String, String> conexao = cliente.connect()) {
            assertThat(conexao.sync().publish(EventoVersaoRegistrada.CANAL, "primeiro")).isEqualTo(1);
            conexao.sync().publish(EventoVersaoRegistrada.CANAL, "segundo");

            assertThat(recebidas.poll(5, SECONDS)).isEqualTo("primeiro");
            assertThat(recebidas.poll(5, SECONDS)).isEqualTo("segundo");
        } finally {
            cliente.shutdown();
        }
    }
}
