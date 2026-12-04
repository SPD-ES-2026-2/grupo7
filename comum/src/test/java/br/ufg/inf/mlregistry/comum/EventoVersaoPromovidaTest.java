package br.ufg.inf.mlregistry.comum;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EventoVersaoPromovidaTest {

    private static final String EXEMPLO = "/evento-versao-promovida.json";

    @Test
    void leOExemploDaSecao44() {
        EventoVersaoPromovida evento = EventosJson.ler(recurso(EXEMPLO));

        assertThat(evento.eventoId()).isEqualTo("3f1c2a9e-7b4d-4c1e-9a52-0d6e8f3b2c71");
        assertThat(evento.tipo()).isEqualTo(EventoVersaoPromovida.TIPO);
        assertThat(evento.versaoEsquema()).isEqualTo(1);
        assertThat(evento.ocorridoEm()).isEqualTo(Instant.parse("2026-12-05T14:03:22Z"));
        assertThat(evento.origem()).isEqualTo("desktop");

        EventoVersaoPromovida.Dados dados = evento.dados();
        assertThat(dados.instalacaoId()).isEqualTo("b51f0c7e-2d8a-4f3b-9c61-7a2e4d9f0b13");
        assertThat(dados.execucaoId()).isEqualTo(42L);
        assertThat(dados.modeloNome()).isEqualTo("churn-classifier");
        assertThat(dados.tarefa()).isEqualTo(TarefaML.CLASSIFICACAO);
        assertThat(dados.parametros()).containsEntry("max_depth", "6");
        assertThat(dados.metricas()).containsEntry("auc", 0.91);
        assertThat(dados.datasets()).singleElement().satisfies(ds -> {
            assertThat(ds.caminho()).isEqualTo("data/clientes_v2_1.parquet");
            assertThat(ds.numLinhas()).isEqualTo(10_000L);
            assertThat(ds.papel()).isEqualTo(PapelDataset.TREINO);
        });
    }

    @Test
    void idaEVoltaPreservaOEvento() {
        EventoVersaoPromovida original = EventoVersaoPromovida.novo(dadosDeExemplo(), relogioFixo());

        EventoVersaoPromovida lido = EventosJson.ler(EventosJson.escrever(original));

        assertThat(lido).isEqualTo(original);
    }

    @Test
    void escreveADataEmIso8601() {
        String json = EventosJson.escrever(EventoVersaoPromovida.novo(dadosDeExemplo(), relogioFixo()));

        assertThat(json).contains("\"ocorridoEm\":\"2026-12-05T14:03:22Z\"");
    }

    @Test
    void novoPreencheOEnvelope() {
        EventoVersaoPromovida evento = EventoVersaoPromovida.novo(dadosDeExemplo(), relogioFixo());

        assertThat(UUID.fromString(evento.eventoId())).isNotNull();
        assertThat(evento.tipo()).isEqualTo("VersaoPromovida");
        assertThat(evento.versaoEsquema()).isEqualTo(EventoVersaoPromovida.VERSAO_ESQUEMA);
        assertThat(evento.origem()).isEqualTo("desktop");
        assertThat(evento.ocorridoEm()).isEqualTo(Instant.parse("2026-12-05T14:03:22Z"));
    }

    @Test
    void ignoraCamposDesconhecidos() {
        String json = recurso(EXEMPLO).replace("\"origem\": \"desktop\",", "\"origem\": \"desktop\", \"campoNovo\": true,");

        assertThat(EventosJson.ler(json).origem()).isEqualTo("desktop");
    }

    @Test
    void datasetSemNumeroDeLinhasViajaComoNulo() {
        String json = recurso(EXEMPLO).replace("\"numLinhas\": 10000,", "\"numLinhas\": null,");

        assertThat(EventosJson.ler(json).dados().datasets().getFirst().numLinhas()).isNull();
    }

    @Test
    void jsonNuloNaoEEvento() {
        assertThatThrownBy(() -> EventosJson.ler("null"))
                .isInstanceOf(EventoInvalidoException.class)
                .hasMessage("JSON de evento vazio");
    }

    @Test
    void jsonInvalidoViraExcecaoDoDominio() {
        assertThatThrownBy(() -> EventosJson.ler("{ isto não é json"))
                .isInstanceOf(EventoInvalidoException.class);
    }

    private static EventoVersaoPromovida.Dados dadosDeExemplo() {
        return new EventoVersaoPromovida.Dados(
                "b51f0c7e-2d8a-4f3b-9c61-7a2e4d9f0b13",
                42L,
                "churn",
                "baseline-xgboost",
                "churn-classifier",
                TarefaML.CLASSIFICACAO,
                "artefatos/churn-classifier/execucao-42.joblib",
                Map.of("max_depth", "6"),
                Map.of("auc", 0.91),
                List.of(new EventoVersaoPromovida.DatasetDoEvento(
                        "clientes", "2.1", "data/clientes_v2_1.parquet", 10_000L,
                        "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08",
                        PapelDataset.TREINO)));
    }

    private static Clock relogioFixo() {
        return Clock.fixed(Instant.parse("2026-12-05T14:03:22Z"), ZoneOffset.UTC);
    }

    private static String recurso(String caminho) {
        try (InputStream in = EventoVersaoPromovidaTest.class.getResourceAsStream(caminho)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
