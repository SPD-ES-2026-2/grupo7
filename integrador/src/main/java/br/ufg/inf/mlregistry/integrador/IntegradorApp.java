package br.ufg.inf.mlregistry.integrador;

import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import io.lettuce.core.RedisException;
import io.lettuce.core.RedisURI;
import java.net.URI;
import java.time.Clock;
import java.util.concurrent.CountDownLatch;
import org.apache.camel.CamelContext;
import org.apache.camel.ProducerTemplate;
import org.apache.camel.impl.DefaultCamelContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Processo do integrador. Sem argumentos, assina o canal dos eventos no Redis e entrega cada
 * mensagem à {@link RotaDePromocao}, que registra a versão no catálogo. Com o argumento
 * {@code reprocessar}, passa de novo pela rota os eventos da fila de erros e termina.
 *
 * <p>Os endereços vêm das propriedades {@code mlregistry.redis} (padrão
 * {@code redis://localhost:6379}, o do {@code docker-compose.yml}) e {@code mlregistry.api}
 * (padrão {@code http://localhost:8080}).
 */
public final class IntegradorApp {

    private static final Logger LOG = LoggerFactory.getLogger(IntegradorApp.class);
    private static final String REDIS_PADRAO = "redis://localhost:6379";
    private static final String API_PADRAO = "http://localhost:8080";
    private static final String REPROCESSAR = "reprocessar";
    private static final String ENTRADA_DO_REPROCESSAMENTO = "direct:reprocessar";

    private IntegradorApp() {
    }

    public static void main(String[] args) throws Exception {
        String redis = System.getProperty("mlregistry.redis", REDIS_PADRAO);
        URI api = URI.create(System.getProperty("mlregistry.api", API_PADRAO));
        RedisURI endereco = RedisURI.create(redis);
        String hostEPorta = endereco.getHost() + ":" + endereco.getPort();
        boolean reprocessar = args.length > 0 && REPROCESSAR.equals(args[0]);

        FilaDeErrosRedis fila;
        RetornoRedis retorno;
        try {
            fila = FilaDeErrosRedis.conectar(redis);
            retorno = RetornoRedis.conectar(redis);
        } catch (RedisException e) {
            LOG.error("Não foi possível conectar ao Redis em {}: {}", hostEPorta, e.getMessage());
            System.exit(1);
            return;
        }
        String entrada = reprocessar ? ENTRADA_DO_REPROCESSAMENTO : RotaDePromocao.ENTRADA;
        CamelContext camel = new DefaultCamelContext();
        camel.getShutdownStrategy().setTimeout(10);
        camel.addRoutes(new RotaDePromocao(entrada, new ProcessadorDeEventos(), new ClienteCatalogo(api), fila,
                retorno, RotaDePromocao.PRIMEIRA_ESPERA, Clock.systemUTC()));
        camel.start();
        ProducerTemplate produtor = camel.createProducerTemplate();

        if (reprocessar) {
            int feitas = new Reprocessamento(fila, json -> produtor.sendBody(entrada, json)).reprocessar();
            LOG.info("Reprocessamento terminado: {} evento(s) da fila {} passaram de novo pela rota. "
                    + "Restam {} na fila.", feitas, FilaDeErrosRedis.CHAVE, fila.tamanho());
            camel.stop();
            fila.close();
            retorno.close();
            return;
        }
        ouvir(redis, hostEPorta, api, camel, produtor, fila, retorno);
    }

    private static void ouvir(String redis, String hostEPorta, URI api, CamelContext camel, ProducerTemplate produtor,
            FilaDeErrosRedis fila, RetornoRedis retorno) throws InterruptedException {
        AssinanteRedis assinante;
        try {
            assinante = AssinanteRedis.assinar(redis, json -> produtor.sendBody(RotaDePromocao.ENTRADA, json));
        } catch (RedisException e) {
            LOG.error("Não foi possível assinar o canal {} no Redis em {}: {}", EventoVersaoPromovida.CANAL,
                    hostEPorta, e.getMessage());
            camel.stop();
            fila.close();
            retorno.close();
            System.exit(1);
            return;
        }

        CountDownLatch encerrado = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            assinante.close();
            camel.stop();
            fila.close();
            retorno.close();
            LOG.info("Integrador encerrado.");
            encerrado.countDown();
        }, "encerramento"));
        LOG.info("Integrador assinando o canal {} no Redis em {} e registrando as versões na API em {}. "
                + "Ctrl+C encerra.", EventoVersaoPromovida.CANAL, hostEPorta, api);
        encerrado.await();
    }
}
