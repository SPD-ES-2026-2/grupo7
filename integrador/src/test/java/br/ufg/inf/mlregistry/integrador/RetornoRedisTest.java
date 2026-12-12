package br.ufg.inf.mlregistry.integrador;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;

import br.ufg.inf.mlregistry.comum.Estagio;
import br.ufg.inf.mlregistry.comum.EventoVersaoRegistrada;
import br.ufg.inf.mlregistry.comum.EventosJson;
import io.lettuce.core.RedisClient;
import io.lettuce.core.pubsub.RedisPubSubAdapter;
import io.lettuce.core.pubsub.StatefulRedisPubSubConnection;
import java.time.Instant;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Publicação do retorno contra um Redis de verdade, em container.
 */
@Testcontainers(disabledWithoutDocker = true)
class RetornoRedisTest {

    @Container
    private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7.4-alpine").withExposedPorts(6379);

    @Test
    void retornoChegaAQuemAssinaOCanal() throws InterruptedException {
        String uri = "redis://" + REDIS.getHost() + ":" + REDIS.getMappedPort(6379);
        EventoVersaoRegistrada evento = new EventoVersaoRegistrada(EventoVersaoRegistrada.TIPO, 1,
                Instant.parse("2026-12-11T22:00:00Z"), "e1", "instalacao-a", 42, "m1", "churn-classifier", "v1", 3,
                Estagio.NENHUM);
        BlockingQueue<String> recebidas = new LinkedBlockingQueue<>();
        RedisClient cliente = RedisClient.create(uri);
        try (StatefulRedisPubSubConnection<String, String> assinatura = cliente.connectPubSub();
                RetornoRedis retorno = RetornoRedis.conectar(uri)) {
            assinatura.addListener(new RedisPubSubAdapter<>() {
                @Override
                public void message(String canal, String mensagem) {
                    recebidas.add(mensagem);
                }
            });
            assinatura.sync().subscribe(EventoVersaoRegistrada.CANAL);

            retorno.devolver(evento);

            assertThat(EventosJson.lerRetorno(recebidas.poll(5, SECONDS))).isEqualTo(evento);
        } finally {
            cliente.shutdown();
        }
    }
}
