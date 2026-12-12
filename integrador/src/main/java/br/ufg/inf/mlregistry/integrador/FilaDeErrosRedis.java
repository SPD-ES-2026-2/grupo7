package br.ufg.inf.mlregistry.integrador;

import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;
import java.util.Optional;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Fila de erros numa lista do Redis, {@value #CHAVE}. Cada entrada é um JSON de
 * {@link EntradaDaFilaDeErros}. A entrada nova vai para o início da lista ({@code LPUSH}), e a
 * mais antiga fica no fim, de onde o reprocessamento lê.
 *
 * <p>Diferente do canal de Pub/Sub, a lista guarda as entradas até alguém removê-las.
 */
public final class FilaDeErrosRedis implements FilaDeErros, AutoCloseable {

    /** Chave da lista no Redis. */
    public static final String CHAVE = "mlregistry.dlq";

    private static final JsonMapper JSON = JsonMapper.builder()
            .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();

    private final RedisClient cliente;
    private final StatefulRedisConnection<String, String> conexao;

    private FilaDeErrosRedis(RedisClient cliente, StatefulRedisConnection<String, String> conexao) {
        this.cliente = cliente;
        this.conexao = conexao;
    }

    /**
     * @param uri endereço do Redis, como {@code redis://localhost:6379}
     * @throws io.lettuce.core.RedisException se o Redis não responder
     */
    public static FilaDeErrosRedis conectar(String uri) {
        RedisClient cliente = RedisClient.create(uri);
        try {
            return new FilaDeErrosRedis(cliente, cliente.connect());
        } catch (RuntimeException e) {
            cliente.shutdown();
            throw e;
        }
    }

    @Override
    public void guardar(EntradaDaFilaDeErros entrada) {
        comandos().lpush(CHAVE, JSON.writeValueAsString(entrada));
    }

    /** Quantas entradas a fila tem agora. */
    public long tamanho() {
        return comandos().llen(CHAVE);
    }

    /** A entrada mais antiga, sem removê-la. */
    public Optional<EntradaDaFilaDeErros> maisAntiga() {
        return Optional.ofNullable(comandos().lindex(CHAVE, -1))
                .map(json -> JSON.readValue(json, EntradaDaFilaDeErros.class));
    }

    /** Remove a entrada mais antiga. */
    public void removerMaisAntiga() {
        comandos().rpop(CHAVE);
    }

    private RedisCommands<String, String> comandos() {
        return conexao.sync();
    }

    @Override
    public void close() {
        conexao.close();
        cliente.shutdown();
    }
}
