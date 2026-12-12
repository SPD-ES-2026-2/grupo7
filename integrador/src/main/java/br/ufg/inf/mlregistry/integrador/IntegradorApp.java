package br.ufg.inf.mlregistry.integrador;

import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import io.lettuce.core.RedisException;
import io.lettuce.core.RedisURI;
import java.net.URI;
import java.util.concurrent.CountDownLatch;
import org.apache.camel.CamelContext;
import org.apache.camel.ProducerTemplate;
import org.apache.camel.impl.DefaultCamelContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Processo do integrador: assina o canal dos eventos no Redis e entrega cada mensagem à
 * {@link RotaDePromocao}, que registra a versão no catálogo.
 *
 * <p>Os endereços vêm das propriedades {@code mlregistry.redis} (padrão
 * {@code redis://localhost:6379}, o do {@code docker-compose.yml}) e {@code mlregistry.api}
 * (padrão {@code http://localhost:8080}).
 */
public final class IntegradorApp {

    private static final Logger LOG = LoggerFactory.getLogger(IntegradorApp.class);
    private static final String REDIS_PADRAO = "redis://localhost:6379";
    private static final String API_PADRAO = "http://localhost:8080";

    private IntegradorApp() {
    }

    public static void main(String[] args) throws Exception {
        String uri = System.getProperty("mlregistry.redis", REDIS_PADRAO);
        URI api = URI.create(System.getProperty("mlregistry.api", API_PADRAO));
        RedisURI endereco = RedisURI.create(uri);
        String hostEPorta = endereco.getHost() + ":" + endereco.getPort();

        CamelContext camel = new DefaultCamelContext();
        camel.getShutdownStrategy().setTimeout(10);
        camel.addRoutes(new RotaDePromocao(RotaDePromocao.ENTRADA, new ProcessadorDeEventos(),
                new ClienteCatalogo(api)));
        camel.start();
        ProducerTemplate produtor = camel.createProducerTemplate();

        AssinanteRedis assinante;
        try {
            assinante = AssinanteRedis.assinar(uri, json -> produtor.sendBody(RotaDePromocao.ENTRADA, json));
        } catch (RedisException e) {
            LOG.error("Não foi possível assinar o canal {} no Redis em {}: {}", EventoVersaoPromovida.CANAL,
                    hostEPorta, e.getMessage());
            camel.stop();
            System.exit(1);
            return;
        }

        CountDownLatch encerrado = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            assinante.close();
            camel.stop();
            LOG.info("Integrador encerrado.");
            encerrado.countDown();
        }, "encerramento"));
        LOG.info("Integrador assinando o canal {} no Redis em {} e registrando as versões na API em {}. "
                + "Ctrl+C encerra.", EventoVersaoPromovida.CANAL, hostEPorta, api);
        encerrado.await();
    }
}
