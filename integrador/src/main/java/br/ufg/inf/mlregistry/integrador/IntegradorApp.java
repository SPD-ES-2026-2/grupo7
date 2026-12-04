package br.ufg.inf.mlregistry.integrador;

import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import io.lettuce.core.RedisException;
import io.lettuce.core.RedisURI;
import java.util.concurrent.CountDownLatch;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Processo do integrador na entrega parcial: assina o canal dos eventos e registra cada um no log.
 *
 * <p>O endereço do Redis vem da propriedade {@code mlregistry.redis}; sem ela, é
 * {@code redis://localhost:6379}, o do {@code docker-compose.yml}.
 */
public final class IntegradorApp {

    private static final Logger LOG = LoggerFactory.getLogger(IntegradorApp.class);
    private static final String REDIS_PADRAO = "redis://localhost:6379";

    private IntegradorApp() {
    }

    public static void main(String[] args) throws InterruptedException {
        String uri = System.getProperty("mlregistry.redis", REDIS_PADRAO);
        RedisURI endereco = RedisURI.create(uri);
        String hostEPorta = endereco.getHost() + ":" + endereco.getPort();
        ProcessadorDeEventos processador = new ProcessadorDeEventos();

        AssinanteRedis assinante;
        try {
            assinante = AssinanteRedis.assinar(uri, processador::processar);
        } catch (RedisException e) {
            LOG.error("Não foi possível assinar o canal {} no Redis em {}: {}", EventoVersaoPromovida.CANAL,
                    hostEPorta, e.getMessage());
            System.exit(1);
            return;
        }

        CountDownLatch encerrado = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            assinante.close();
            LOG.info("Integrador encerrado.");
            encerrado.countDown();
        }, "encerramento"));
        LOG.info("Integrador assinando o canal {} no Redis em {}. Ctrl+C encerra.", EventoVersaoPromovida.CANAL,
                hostEPorta);
        encerrado.await();
    }
}
