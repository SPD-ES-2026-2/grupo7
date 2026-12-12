package br.ufg.inf.mlregistry.integrador;

import static org.assertj.core.api.Assertions.assertThat;

import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Fila de erros e reprocessamento contra um Redis de verdade, em container.
 */
@Testcontainers(disabledWithoutDocker = true)
class FilaDeErrosRedisTest {

    @Container
    private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7.4-alpine").withExposedPorts(6379);
    private static final Instant AGORA = Instant.parse("2026-12-11T22:00:00Z");

    private FilaDeErrosRedis fila;
    private RedisClient cliente;
    private StatefulRedisConnection<String, String> conexao;

    @BeforeEach
    void conectar() {
        fila = FilaDeErrosRedis.conectar(uri());
        cliente = RedisClient.create(uri());
        conexao = cliente.connect();
        conexao.sync().del(FilaDeErrosRedis.CHAVE);
    }

    @AfterEach
    void desconectar() {
        fila.close();
        conexao.close();
        cliente.shutdown();
    }

    @Test
    void entradaVaiParaAListaComOErroEAMensagemOriginal() {
        fila.guardar(new EntradaDaFilaDeErros("{\"eventoId\":\"e1\"}", "e1",
                "POST /datasets respondeu 400: Um ou mais campos estão inválidos.", 1, AGORA));

        assertThat(conexao.sync().llen(FilaDeErrosRedis.CHAVE)).isEqualTo(1);
        JsonNode gravada = JsonMapper.builder().build().readTree(conexao.sync().lindex(FilaDeErrosRedis.CHAVE, 0));
        assertThat(gravada.get("mensagem").asString()).isEqualTo("{\"eventoId\":\"e1\"}");
        assertThat(gravada.get("eventoId").asString()).isEqualTo("e1");
        assertThat(gravada.get("erro").asString()).startsWith("POST /datasets respondeu 400");
        assertThat(gravada.get("tentativas").asInt()).isEqualTo(1);
        assertThat(gravada.get("falhouEm").asString()).isEqualTo("2026-12-11T22:00:00Z");
    }

    @Test
    void maisAntigaSaiPrimeiro() {
        fila.guardar(entrada("e1"));
        fila.guardar(entrada("e2"));

        assertThat(fila.tamanho()).isEqualTo(2);
        assertThat(fila.maisAntiga()).hasValueSatisfying(e -> assertThat(e.eventoId()).isEqualTo("e1"));
        fila.removerMaisAntiga();
        assertThat(fila.maisAntiga()).hasValueSatisfying(e -> assertThat(e.eventoId()).isEqualTo("e2"));
        fila.removerMaisAntiga();
        assertThat(fila.maisAntiga()).isEmpty();
    }

    @Test
    void reprocessamentoEntregaDoMaisAntigoAoMaisNovoEEsvaziaAFila() {
        fila.guardar(entrada("e1"));
        fila.guardar(entrada("e2"));
        List<String> entregues = new ArrayList<>();

        int feitas = new Reprocessamento(fila, entregues::add).reprocessar();

        assertThat(feitas).isEqualTo(2);
        assertThat(entregues).containsExactly("mensagem de e1", "mensagem de e2");
        assertThat(fila.tamanho()).isZero();
    }

    @Test
    void eventoQueFalhaDeNovoVoltaParaAFilaETentadoUmaVezSo() {
        fila.guardar(entrada("e1"));
        fila.guardar(entrada("e2"));
        List<String> entregues = new ArrayList<>();

        // Como a rota faz: o evento que falha volta para a fila.
        int feitas = new Reprocessamento(fila, mensagem -> {
            entregues.add(mensagem);
            fila.guardar(new EntradaDaFilaDeErros(mensagem, mensagem.substring(12), "API fora do ar", 4, AGORA));
        }).reprocessar();

        assertThat(feitas).isEqualTo(2);
        assertThat(entregues).containsExactly("mensagem de e1", "mensagem de e2");
        assertThat(fila.tamanho()).isEqualTo(2);
        assertThat(fila.maisAntiga()).hasValueSatisfying(e -> assertThat(e.erro()).isEqualTo("API fora do ar"));
    }

    @Test
    void filaVaziaNaoEntregaNada() {
        assertThat(new Reprocessamento(fila, mensagem -> {
            throw new AssertionError("nada deveria ser entregue");
        }).reprocessar()).isZero();
    }

    private static EntradaDaFilaDeErros entrada(String eventoId) {
        return new EntradaDaFilaDeErros("mensagem de " + eventoId, eventoId, "erro", 1, AGORA);
    }

    private static String uri() {
        return "redis://" + REDIS.getHost() + ":" + REDIS.getMappedPort(6379);
    }
}
