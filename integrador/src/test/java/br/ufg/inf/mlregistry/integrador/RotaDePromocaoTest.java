package br.ufg.inf.mlregistry.integrador;

import static br.ufg.inf.mlregistry.integrador.EventosDeTeste.HASH_A;
import static br.ufg.inf.mlregistry.integrador.EventosDeTeste.HASH_B;
import static br.ufg.inf.mlregistry.integrador.EventosDeTeste.INSTALACAO;
import static br.ufg.inf.mlregistry.integrador.EventosDeTeste.dataset;
import static br.ufg.inf.mlregistry.integrador.EventosDeTeste.evento;
import static org.assertj.core.api.Assertions.assertThat;

import br.ufg.inf.mlregistry.comum.Estagio;
import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import br.ufg.inf.mlregistry.comum.EventoVersaoRegistrada;
import br.ufg.inf.mlregistry.comum.EventosJson;
import br.ufg.inf.mlregistry.comum.PapelDataset;
import br.ufg.inf.mlregistry.comum.TarefaML;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.apache.camel.CamelContext;
import org.apache.camel.ProducerTemplate;
import org.apache.camel.impl.DefaultCamelContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;

/**
 * Rota de promoção com um catálogo e uma fila de erros em memória. A entrada é um
 * {@code direct:}, que processa na thread do teste, em vez da fila {@code seda:} usada em
 * produção. A espera entre as novas tentativas é de 10 ms.
 */
class RotaDePromocaoTest {

    private static final Instant AGORA = Instant.parse("2026-12-11T22:00:00Z");

    private final CatalogoFalso catalogo = new CatalogoFalso();
    private final List<EntradaDaFilaDeErros> filaDeErros = new ArrayList<>();
    private FilaDeErros fila = filaDeErros::add;
    private final List<EventoVersaoRegistrada> retornos = new ArrayList<>();
    private RetornoAoDesktop retorno = retornos::add;
    private final ListAppender<ILoggingEvent> log = new ListAppender<>();
    private final Logger logger = (Logger) LoggerFactory.getLogger(RotaDePromocao.class);
    private CamelContext camel;
    private ProducerTemplate produtor;

    @BeforeEach
    void subirRota() throws Exception {
        log.start();
        logger.addAppender(log);
        camel = new DefaultCamelContext();
        camel.addRoutes(new RotaDePromocao("direct:eventos", new ProcessadorDeEventos(), catalogo,
                entrada -> fila.guardar(entrada), evento -> retorno.devolver(evento), Duration.ofMillis(10),
                Clock.fixed(AGORA, ZoneOffset.UTC)));
        camel.start();
        produtor = camel.createProducerTemplate();
    }

    @AfterEach
    void pararRota() {
        camel.stop();
        logger.detachAppender(log);
    }

    @Test
    void eventoNovoCadastraDatasetsModeloEVersao() {
        EventoVersaoPromovida evento = evento(42, dataset("clientes", HASH_A, PapelDataset.TREINO),
                dataset("pedidos", HASH_B, PapelDataset.VALIDACAO));

        enviar(evento);

        assertThat(catalogo.datasetsPorHash).containsOnlyKeys(HASH_A, HASH_B);
        assertThat(catalogo.modelosPorNome.get("churn-classifier"))
                .isEqualTo(new CatalogoFalso.Modelo("m1", "churn-classifier", TarefaML.CLASSIFICACAO, "churn"));
        assertThat(catalogo.versoes).singleElement().satisfies(versao -> {
            assertThat(versao.modeloId()).isEqualTo("m1");
            assertThat(versao.numero()).isEqualTo(1);
            assertThat(versao.evento()).isEqualTo(evento);
        });
        assertThat(catalogo.chamadas()).containsExactly("datasetPorHash", "cadastrarDataset", "datasetPorHash",
                "cadastrarDataset", "modeloPorNome", "criarModelo", "criarVersao");
    }

    @Test
    void datasetEModeloJaCadastradosSaoReaproveitados() {
        enviar(evento(1, dataset("clientes", HASH_A, PapelDataset.TREINO)));

        enviar(evento(2, dataset("clientes", HASH_A, PapelDataset.TREINO),
                dataset("pedidos", HASH_B, PapelDataset.TESTE)));

        assertThat(catalogo.modelosPorNome).hasSize(1);
        assertThat(catalogo.versoes).extracting(CatalogoFalso.Versao::numero).containsExactly(1, 2);
        assertThat(catalogo.versoes).extracting(v -> v.evento().dados().execucaoId()).containsExactly(1L, 2L);
        assertThat(catalogo.chamadas().stream().filter("cadastrarDataset"::equals)).hasSize(2);
        assertThat(catalogo.chamadas().stream().filter("criarModelo"::equals)).hasSize(1);
    }

    @Test
    void eventoRepetidoNaoCriaSegundaVersaoNemViraErro() {
        EventoVersaoPromovida evento = evento(42, dataset("clientes", HASH_A, PapelDataset.TREINO));

        enviar(evento);
        enviar(evento);

        assertThat(catalogo.versoes).hasSize(1);
        assertThat(log.list).noneMatch(linha -> linha.getLevel() == Level.ERROR);
        assertThat(log.list).filteredOn(linha -> linha.getFormattedMessage().contains("já processado"))
                .singleElement().satisfies(linha -> {
                    assertThat(linha.getLevel()).isEqualTo(Level.INFO);
                    assertThat(linha.getFormattedMessage()).isEqualTo("Evento " + evento.eventoId()
                            + " já processado: a execução 42 da instalação " + INSTALACAO
                            + " já é uma versão do modelo churn-classifier. Nada foi criado.");
                });
    }

    @Test
    void mensagemQueNaoEEventoNaoChegaAoCatalogo() {
        produtor.sendBody("direct:eventos", "{ isto não é json");
        produtor.sendBody("direct:eventos", "null");

        assertThat(catalogo.chamadas()).isEmpty();
    }

    @Test
    void versaoRegistradaVoltaParaODesktop() {
        EventoVersaoPromovida evento = evento(42);

        enviar(evento);

        assertThat(retornos).containsExactly(new EventoVersaoRegistrada(EventoVersaoRegistrada.TIPO, 1, AGORA,
                evento.eventoId(), INSTALACAO, 42, "m1", "churn-classifier", "v1", 1, Estagio.NENHUM));
    }

    @Test
    void eventoJaProcessadoDevolveAVersaoQueJaExistia() {
        EventoVersaoPromovida evento = evento(42);

        enviar(evento);
        enviar(evento);

        assertThat(retornos).hasSize(2).extracting(EventoVersaoRegistrada::versaoId).containsOnly("v1");
        assertThat(catalogo.chamadas()).containsOnlyOnce("versaoPorOrigem");
    }

    @Test
    void falhaNoRetornoNaoMandaOEventoParaAFila() {
        retorno = evento -> {
            throw new IllegalStateException("Redis fora do ar");
        };
        EventoVersaoPromovida evento = evento(42);

        enviar(evento);

        assertThat(catalogo.versoes).hasSize(1);
        assertThat(filaDeErros).isEmpty();
        assertThat(log.list).last().satisfies(linha -> {
            assertThat(linha.getLevel()).isEqualTo(Level.WARN);
            assertThat(linha.getFormattedMessage()).isEqualTo("Evento " + evento.eventoId() + ": a versão está no "
                    + "catálogo, mas o retorno ao desktop falhou (Redis fora do ar). "
                    + "O desktop sincroniza pela API ao abrir.");
        });
    }

    @Test
    void apiForaDoArQuePassaNumaNovaTentativaRegistraAVersao() {
        catalogo.falharEm("modeloPorNome", () -> new ApiForaDoArException("GET /modelos: a API não respondeu", null));

        enviar(evento(42));

        assertThat(catalogo.versoes).hasSize(1);
        assertThat(filaDeErros).isEmpty();
        assertThat(catalogo.chamadas().stream().filter("modeloPorNome"::equals)).hasSize(2);
        assertThat(log.list).filteredOn(linha -> linha.getLevel() == Level.WARN).singleElement()
                .satisfies(linha -> assertThat(linha.getFormattedMessage())
                        .endsWith("GET /modelos: a API não respondeu. Nova tentativa (1 de 3)."));
    }

    @Test
    void erro5xxQuePassaNumaNovaTentativaRegistraAVersao() {
        catalogo.falharEm("criarVersao", () -> new RespostaDeErroException("POST /modelos/m1/versoes", 503, ""));

        enviar(evento(42));

        assertThat(catalogo.versoes).hasSize(1);
        assertThat(filaDeErros).isEmpty();
    }

    @Test
    void falhaQueNaoPassaEsgotaAsNovasTentativasEVaiParaAFila() {
        catalogo.falharEm("modeloPorNome", () -> new ApiForaDoArException("GET /modelos: a API não respondeu", null),
                () -> new ApiForaDoArException("GET /modelos: a API não respondeu", null),
                () -> new RespostaDeErroException("GET /modelos", 502, "Bad Gateway"),
                () -> new ApiForaDoArException("GET /modelos: a API não respondeu", null));
        EventoVersaoPromovida evento = evento(42);
        String json = EventosJson.escrever(evento);

        produtor.sendBody("direct:eventos", json);

        assertThat(catalogo.versoes).isEmpty();
        assertThat(catalogo.chamadas().stream().filter("modeloPorNome"::equals)).hasSize(4);
        assertThat(filaDeErros).containsExactly(new EntradaDaFilaDeErros(json, evento.eventoId(),
                "GET /modelos: a API não respondeu", 4, AGORA));
        assertThat(log.list).filteredOn(linha -> linha.getLevel() == Level.WARN).hasSize(3);
        assertThat(log.list).last().satisfies(linha -> assertThat(linha.getFormattedMessage())
                .isEqualTo("Evento " + evento.eventoId() + " foi para a fila de erros depois de 4 tentativa(s): "
                        + "GET /modelos: a API não respondeu"));
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 404, 422})
    void erro4xxVaiDiretoParaAFila(int status) {
        catalogo.falharEm("criarVersao", () -> new RespostaDeErroException("POST /modelos/m1/versoes", status,
                "recusado"));
        EventoVersaoPromovida evento = evento(42);

        enviar(evento);

        assertThat(catalogo.versoes).isEmpty();
        assertThat(catalogo.chamadas().stream().filter("criarVersao"::equals)).hasSize(1);
        assertThat(filaDeErros).singleElement().satisfies(entrada -> {
            assertThat(entrada.eventoId()).isEqualTo(evento.eventoId());
            assertThat(entrada.tentativas()).isEqualTo(1);
            assertThat(entrada.erro()).isEqualTo("POST /modelos/m1/versoes respondeu " + status + ": recusado");
        });
    }

    @Test
    void conflitoNoCadastroDoDatasetNaoEEventoJaProcessado() {
        catalogo.falharEm("cadastrarDataset", () -> new RespostaDeErroException("POST /datasets", 409,
                "Já existe o dataset clientes na versão 1.0."));

        enviar(evento(42, dataset("clientes", HASH_A, PapelDataset.TREINO)));

        assertThat(catalogo.versoes).isEmpty();
        assertThat(filaDeErros).singleElement()
                .satisfies(entrada -> assertThat(entrada.erro()).endsWith("Já existe o dataset clientes na versão 1.0."));
    }

    @Test
    void eventoNaFilaDeErrosNaoInterrompeOsProximos() {
        catalogo.falharEm("criarVersao", () -> new RespostaDeErroException("POST /modelos/m1/versoes", 400, ""));

        enviar(evento(1));
        enviar(evento(2));

        assertThat(filaDeErros).hasSize(1);
        assertThat(catalogo.versoes).extracting(v -> v.evento().dados().execucaoId()).containsExactly(2L);
        assertThat(catalogo.versoes.getFirst().evento().dados().instalacaoId()).isEqualTo(INSTALACAO);
    }

    @Test
    void semAFilaDeErrosAMensagemInteiraVaiParaOLog() {
        fila = entrada -> {
            throw new IllegalStateException("Redis fora do ar");
        };
        catalogo.falharEm("criarVersao", () -> new RespostaDeErroException("POST /modelos/m1/versoes", 400, ""));
        String json = EventosJson.escrever(evento(42));

        produtor.sendBody("direct:eventos", json);

        assertThat(log.list).last().satisfies(linha -> {
            assertThat(linha.getLevel()).isEqualTo(Level.ERROR);
            assertThat(linha.getFormattedMessage()).contains("não guardado na fila de erros (Redis fora do ar)")
                    .endsWith("Mensagem: " + json);
        });
    }

    private void enviar(EventoVersaoPromovida evento) {
        produtor.sendBody("direct:eventos", EventosJson.escrever(evento));
    }
}
