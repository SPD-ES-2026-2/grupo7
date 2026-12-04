package br.ufg.inf.mlregistry.integrador;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;

import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Assinatura num Redis de verdade: o que o desktop publica chega ao integrador.
 */
@Testcontainers(disabledWithoutDocker = true)
class AssinanteRedisTest {

    @Container
    private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7.4-alpine").withExposedPorts(6379);

    private RedisClient cliente;
    private StatefulRedisConnection<String, String> publicacao;

    @BeforeEach
    void conectar() {
        cliente = RedisClient.create(uri());
        publicacao = cliente.connect();
    }

    @AfterEach
    void desconectar() {
        publicacao.close();
        cliente.shutdown();
    }

    @Test
    void mensagemPublicadaNoCanalChegaAoAssinante() throws InterruptedException {
        BlockingQueue<String> recebidas = new LinkedBlockingQueue<>();

        try (AssinanteRedis assinante = AssinanteRedis.assinar(uri(), recebidas::add)) {
            long assinantes = publicacao.sync().publish(EventoVersaoPromovida.CANAL, "{\"eventoId\":\"1\"}");

            assertThat(assinantes).isEqualTo(1);
            assertThat(recebidas.poll(5, SECONDS)).isEqualTo("{\"eventoId\":\"1\"}");
        }
    }

    @Test
    void falhaAoProcessarUmaMensagemNaoDerrubaAAssinatura() throws InterruptedException {
        BlockingQueue<String> recebidas = new LinkedBlockingQueue<>();

        try (AssinanteRedis assinante = AssinanteRedis.assinar(uri(), mensagem -> {
            if (mensagem.equals("quebra")) {
                throw new IllegalStateException("falha de propósito");
            }
            recebidas.add(mensagem);
        })) {
            publicacao.sync().publish(EventoVersaoPromovida.CANAL, "quebra");
            publicacao.sync().publish(EventoVersaoPromovida.CANAL, "segue");

            assertThat(recebidas.poll(5, SECONDS)).isEqualTo("segue");
        }
    }

    @Test
    void depoisDeFecharNinguemMaisRecebe() {
        AssinanteRedis.assinar(uri(), mensagem -> { }).close();

        assertThat(publicacao.sync().publish(EventoVersaoPromovida.CANAL, "{}")).isZero();
    }

    private static String uri() {
        return "redis://" + REDIS.getHost() + ":" + REDIS.getMappedPort(6379);
    }
}
