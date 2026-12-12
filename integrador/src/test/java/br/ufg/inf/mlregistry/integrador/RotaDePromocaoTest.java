package br.ufg.inf.mlregistry.integrador;

import static br.ufg.inf.mlregistry.integrador.EventosDeTeste.HASH_A;
import static br.ufg.inf.mlregistry.integrador.EventosDeTeste.HASH_B;
import static br.ufg.inf.mlregistry.integrador.EventosDeTeste.INSTALACAO;
import static br.ufg.inf.mlregistry.integrador.EventosDeTeste.dataset;
import static br.ufg.inf.mlregistry.integrador.EventosDeTeste.evento;
import static org.assertj.core.api.Assertions.assertThat;

import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import br.ufg.inf.mlregistry.comum.EventosJson;
import br.ufg.inf.mlregistry.comum.PapelDataset;
import br.ufg.inf.mlregistry.comum.TarefaML;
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
import org.slf4j.LoggerFactory;

/**
 * Rota de promoção com um catálogo em memória. A entrada é um {@code direct:}, que processa na
 * thread do teste, em vez da fila {@code seda:} usada em produção.
 */
class RotaDePromocaoTest {

    private final CatalogoFalso catalogo = new CatalogoFalso();
    private final ListAppender<ILoggingEvent> log = new ListAppender<>();
    private final Logger logger = (Logger) LoggerFactory.getLogger(RotaDePromocao.class);
    private CamelContext camel;
    private ProducerTemplate produtor;

    @BeforeEach
    void subirRota() throws Exception {
        log.start();
        logger.addAppender(log);
        camel = new DefaultCamelContext();
        camel.addRoutes(new RotaDePromocao("direct:eventos", new ProcessadorDeEventos(), catalogo));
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
        assertThat(log.list).last().satisfies(linha -> {
            assertThat(linha.getLevel()).isEqualTo(Level.INFO);
            assertThat(linha.getFormattedMessage()).isEqualTo("Evento " + evento.eventoId() + " já processado: "
                    + "a execução 42 da instalação " + INSTALACAO + " já é uma versão do modelo churn-classifier. "
                    + "Nada foi criado.");
        });
    }

    @Test
    void outroErroDaApiNaCriacaoDaVersaoContinuaSendoErro() {
        catalogo.falharEm("criarVersao", () -> new RespostaDeErroException("POST /modelos/m1/versoes", 400,
                "Um ou mais campos estão inválidos."));

        enviar(evento(42));

        assertThat(catalogo.versoes).isEmpty();
        assertThat(log.list).last().satisfies(linha -> assertThat(linha.getLevel()).isEqualTo(Level.ERROR));
    }

    @Test
    void mensagemQueNaoEEventoNaoChegaAoCatalogo() {
        produtor.sendBody("direct:eventos", "{ isto não é json");
        produtor.sendBody("direct:eventos", "null");

        assertThat(catalogo.chamadas()).isEmpty();
    }

    @Test
    void falhaNoCatalogoNaoInterrompeOsProximosEventos() {
        catalogo.falharEm("modeloPorNome",
                () -> new ApiForaDoArException("GET /modelos: a API não respondeu", null));

        enviar(evento(1));
        enviar(evento(2));

        assertThat(catalogo.versoes).extracting(v -> v.evento().dados().execucaoId()).containsExactly(2L);
        assertThat(catalogo.versoes.getFirst().evento().dados().instalacaoId()).isEqualTo(INSTALACAO);
    }

    private void enviar(EventoVersaoPromovida evento) {
        produtor.sendBody("direct:eventos", EventosJson.escrever(evento));
    }
}
