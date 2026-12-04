package br.ufg.inf.mlregistry.desktop.promocao;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import io.lettuce.core.RedisClient;
import io.lettuce.core.pubsub.RedisPubSubAdapter;
import io.lettuce.core.pubsub.StatefulRedisPubSubConnection;
import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Publicação num Redis de verdade: o resultado do PUBLISH diz quantos assinantes receberam.
 */
@Testcontainers(disabledWithoutDocker = true)
class PublicadorRedisTest {

    @Container
    private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7.4-alpine").withExposedPorts(6379);

    @Test
    void semAssinanteDevolveZero() {
        try (PublicadorRedis publicador = new PublicadorRedis(uri())) {
            assertThat(publicador.publicar("{}")).isZero();
        }
    }

    @Test
    void assinanteRecebeOJsonNoCanalDosEventos() throws InterruptedException {
        RedisClient cliente = RedisClient.create(uri());
        try (StatefulRedisPubSubConnection<String, String> assinatura = cliente.connectPubSub();
                PublicadorRedis publicador = new PublicadorRedis(uri())) {
            BlockingQueue<String> recebidos = new LinkedBlockingQueue<>();
            assinatura.addListener(new RedisPubSubAdapter<>() {
                @Override
                public void message(String canal, String mensagem) {
                    recebidos.add(canal + " " + mensagem);
                }
            });
            assinatura.sync().subscribe(EventoVersaoPromovida.CANAL);

            assertThat(publicador.publicar("{\"eventoId\":\"1\"}")).isEqualTo(1);
            assertThat(recebidos.poll(5, SECONDS)).isEqualTo("mlregistry.eventos {\"eventoId\":\"1\"}");
        } finally {
            cliente.shutdown();
        }
    }

    @Test
    void redisForaDoArFalhaSemTravar() throws IOException {
        int portaFechada;
        try (ServerSocket socket = new ServerSocket(0)) {
            portaFechada = socket.getLocalPort();
        }

        try (PublicadorRedis publicador = new PublicadorRedis("redis://localhost:" + portaFechada)) {
            long inicio = System.nanoTime();
            assertThatThrownBy(() -> publicador.publicar("{}")).isInstanceOf(PublicacaoFalhouException.class);
            assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofSeconds(5));
        }
    }

    @Test
    void redisQueCaiDepoisDeConectadoFalhaSemTravar() {
        try (GenericContainer<?> redis = new GenericContainer<>("redis:7.4-alpine").withExposedPorts(6379)) {
            redis.start();
            try (PublicadorRedis publicador = new PublicadorRedis(
                    "redis://" + redis.getHost() + ":" + redis.getMappedPort(6379))) {
                assertThat(publicador.publicar("{}")).isZero();
                redis.stop();

                long inicio = System.nanoTime();
                assertThatThrownBy(() -> publicador.publicar("{}")).isInstanceOf(PublicacaoFalhouException.class);
                assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofSeconds(5));
            }
        }
    }

    private static String uri() {
        return "redis://" + REDIS.getHost() + ":" + REDIS.getMappedPort(6379);
    }
}
