package br.ufg.inf.mlregistry.integrador;

import static org.assertj.core.api.Assertions.assertThat;

import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida.DatasetDoEvento;
import br.ufg.inf.mlregistry.comum.EventosJson;
import br.ufg.inf.mlregistry.comum.PapelDataset;
import br.ufg.inf.mlregistry.comum.TarefaML;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

/**
 * O integrador confere cada mensagem e registra o evento no log antes de seguir para o catálogo (seção 4.6).
 */
class ProcessadorDeEventosTest {

    private static final String INSTALACAO = "b51f0c7e-2d8a-4f3b-9c61-7a2e4d9f0b13";

    private final ListAppender<ILoggingEvent> log = new ListAppender<>();
    private final Logger logger = (Logger) LoggerFactory.getLogger(ProcessadorDeEventos.class);
    private final ProcessadorDeEventos processador = new ProcessadorDeEventos();

    @BeforeEach
    void ouvirOLog() {
        log.start();
        logger.addAppender(log);
    }

    @AfterEach
    void pararDeOuvir() {
        logger.detachAppender(log);
    }

    @Test
    void eventoValidoEAceitoERegistradoNoLog() {
        EventoVersaoPromovida evento = evento(EventoVersaoPromovida.TIPO, EventoVersaoPromovida.VERSAO_ESQUEMA);

        assertThat(processador.validar(EventosJson.escrever(evento))).isPresent();

        assertThat(log.list).singleElement().satisfies(linha -> {
            assertThat(linha.getLevel()).isEqualTo(Level.INFO);
            assertThat(linha.getFormattedMessage()).contains(evento.eventoId(), "execução 42", INSTALACAO,
                    "churn-classifier", "CLASSIFICACAO", "1 dataset");
        });
    }

    @Test
    void jsonInvalidoViraAvisoSemDerrubarOProcesso() {
        assertThat(processador.validar("{ isto não é json")).isEmpty();

        assertThat(log.list).singleElement().satisfies(linha -> {
            assertThat(linha.getLevel()).isEqualTo(Level.WARN);
            assertThat(linha.getFormattedMessage()).startsWith("Mensagem ignorada: não é um evento válido.");
        });
    }

    @Test
    void mensagemNullViraAviso() {
        assertThat(processador.validar("null")).isEmpty();

        assertThat(log.list).singleElement().satisfies(linha -> {
            assertThat(linha.getLevel()).isEqualTo(Level.WARN);
            assertThat(linha.getFormattedMessage())
                    .isEqualTo("Mensagem ignorada: não é um evento válido. Motivo: JSON de evento vazio");
        });
    }

    @Test
    void tipoDesconhecidoEIgnorado() {
        EventoVersaoPromovida evento = evento("VersaoArquivada", EventoVersaoPromovida.VERSAO_ESQUEMA);

        assertThat(processador.validar(EventosJson.escrever(evento))).isEmpty();

        assertThat(log.list).singleElement().satisfies(linha -> {
            assertThat(linha.getLevel()).isEqualTo(Level.WARN);
            assertThat(linha.getFormattedMessage())
                    .isEqualTo("Evento " + evento.eventoId() + " ignorado: tipo VersaoArquivada desconhecido.");
        });
    }

    @Test
    void versaoDeEsquemaDesconhecidaEIgnorada() {
        EventoVersaoPromovida evento = evento(EventoVersaoPromovida.TIPO, 2);

        assertThat(processador.validar(EventosJson.escrever(evento))).isEmpty();

        assertThat(log.list).singleElement().satisfies(linha -> {
            assertThat(linha.getLevel()).isEqualTo(Level.WARN);
            assertThat(linha.getFormattedMessage()).isEqualTo("Evento " + evento.eventoId()
                    + " ignorado: versão de esquema 2 desconhecida. Este integrador entende a versão 1.");
        });
    }

    private static EventoVersaoPromovida evento(String tipo, int versaoEsquema) {
        EventoVersaoPromovida.Dados dados = new EventoVersaoPromovida.Dados(INSTALACAO, 42L, "churn",
                "baseline-xgboost", "churn-classifier", TarefaML.CLASSIFICACAO, "artefatos/churn.joblib",
                Map.of("max_depth", "6"), Map.of("auc", 0.91),
                List.of(new DatasetDoEvento("clientes", "2.1", "data/clientes_v2_1.parquet", 10_000L,
                        "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08", PapelDataset.TREINO)));
        return new EventoVersaoPromovida("3f1c2a9e-7b4d-4c1e-9a52-0d6e8f3b2c71", tipo, versaoEsquema,
                Instant.parse("2026-12-05T14:03:22Z"), EventoVersaoPromovida.ORIGEM_DESKTOP, dados);
    }
}
