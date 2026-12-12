package br.ufg.inf.mlregistry.e2e;

import br.ufg.inf.mlregistry.integrador.AssinanteRedis;
import br.ufg.inf.mlregistry.integrador.ClienteCatalogo;
import br.ufg.inf.mlregistry.integrador.EntradaDaFilaDeErros;
import br.ufg.inf.mlregistry.integrador.FilaDeErrosRedis;
import br.ufg.inf.mlregistry.integrador.ProcessadorDeEventos;
import br.ufg.inf.mlregistry.integrador.RetornoRedis;
import br.ufg.inf.mlregistry.integrador.RotaDePromocao;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import org.apache.camel.CamelContext;
import org.apache.camel.ProducerTemplate;
import org.apache.camel.impl.DefaultCamelContext;

/**
 * O integrador ligado como no {@code IntegradorApp}: fila de erros, retorno, rota Camel e assinatura
 * do canal de eventos. Só a primeira espera entre tentativas é menor, para o teste não demorar.
 */
final class Integrador implements AutoCloseable {

    private static final Duration PRIMEIRA_ESPERA = Duration.ofMillis(100);

    private final FilaDeErrosRedis fila;
    private final RetornoRedis retorno;
    private final CamelContext camel;
    private final AssinanteRedis assinante;

    private Integrador(FilaDeErrosRedis fila, RetornoRedis retorno, CamelContext camel, AssinanteRedis assinante) {
        this.fila = fila;
        this.retorno = retorno;
        this.camel = camel;
        this.assinante = assinante;
    }

    static Integrador iniciar(String redis, URI api) throws Exception {
        FilaDeErrosRedis fila = FilaDeErrosRedis.conectar(redis);
        RetornoRedis retorno = RetornoRedis.conectar(redis);
        CamelContext camel = new DefaultCamelContext();
        camel.addRoutes(new RotaDePromocao(RotaDePromocao.ENTRADA, new ProcessadorDeEventos(), new ClienteCatalogo(api),
                fila, retorno, PRIMEIRA_ESPERA, Clock.systemUTC()));
        camel.start();
        ProducerTemplate produtor = camel.createProducerTemplate();
        AssinanteRedis assinante = AssinanteRedis.assinar(redis,
                json -> produtor.sendBody(RotaDePromocao.ENTRADA, json));
        return new Integrador(fila, retorno, camel, assinante);
    }

    Optional<EntradaDaFilaDeErros> maisAntigaNaFilaDeErros() {
        return fila.maisAntiga();
    }

    @Override
    public void close() {
        assinante.close();
        camel.stop();
        fila.close();
        retorno.close();
    }
}
