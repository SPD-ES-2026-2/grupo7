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
import org.junit.jupiter.api.Test;

/**
 * Evento de retorno do integrador para o desktop.
 */
class EventoVersaoRegistradaTest {

    private static final Instant AGORA = Instant.parse("2026-12-05T14:03:23Z");

    @Test
    void leOExemplo() {
        EventoVersaoRegistrada evento = EventosJson.lerRetorno(recurso("/evento-versao-registrada.json"));

        assertThat(evento).isEqualTo(new EventoVersaoRegistrada("VersaoRegistrada", 1, AGORA,
                "3f1c2a9e-7b4d-4c1e-9a52-0d6e8f3b2c71", "b51f0c7e-2d8a-4f3b-9c61-7a2e4d9f0b13", 42,
                "6b1c9b05aef8e1011da1bc41", "churn-classifier", "6b1c9b05aef8e1011da1bc42", 3, Estagio.NENHUM));
    }

    @Test
    void daCopiaAOrigemEOModeloDaPromocao() {
        EventoVersaoPromovida promocao = new EventoVersaoPromovida("evento-1", EventoVersaoPromovida.TIPO, 1, AGORA,
                "desktop", new EventoVersaoPromovida.Dados("instalacao-a", 42, "churn", "baseline", "churn-classifier",
                        TarefaML.CLASSIFICACAO, "artefatos/churn.joblib", Map.of(), Map.of(), List.of()));

        EventoVersaoRegistrada retorno = EventoVersaoRegistrada.da(promocao, "m1", "v1", 3, Estagio.NENHUM,
                Clock.fixed(AGORA, ZoneOffset.UTC));

        assertThat(retorno.tipo()).isEqualTo(EventoVersaoRegistrada.TIPO);
        assertThat(retorno.versaoEsquema()).isEqualTo(EventoVersaoRegistrada.VERSAO_ESQUEMA);
        assertThat(retorno.ocorridoEm()).isEqualTo(AGORA);
        assertThat(retorno.eventoIdDaPromocao()).isEqualTo("evento-1");
        assertThat(retorno.instalacaoId()).isEqualTo("instalacao-a");
        assertThat(retorno.execucaoId()).isEqualTo(42);
        assertThat(retorno.modeloNome()).isEqualTo("churn-classifier");
    }

    @Test
    void idaEVoltaPreservaOEvento() {
        EventoVersaoRegistrada original = new EventoVersaoRegistrada(EventoVersaoRegistrada.TIPO, 1, AGORA, "evento-1",
                "instalacao-a", 42, "m1", "churn-classifier", "v1", 3, Estagio.STAGING);

        String json = EventosJson.escrever(original);

        assertThat(json).contains("\"ocorridoEm\":\"2026-12-05T14:03:23Z\"").contains("\"estagio\":\"STAGING\"");
        assertThat(EventosJson.lerRetorno(json)).isEqualTo(original);
    }

    @Test
    void retornoSemVersaoNaoEEvento() {
        assertThatThrownBy(() -> EventosJson.lerRetorno("{\"tipo\":\"VersaoRegistrada\",\"versaoEsquema\":1,"
                + "\"ocorridoEm\":\"2026-12-05T14:03:23Z\",\"instalacaoId\":\"a\",\"estagio\":\"NENHUM\"}"))
                .isInstanceOf(EventoInvalidoException.class);
    }

    @Test
    void jsonNuloNaoEEvento() {
        assertThatThrownBy(() -> EventosJson.lerRetorno("null")).isInstanceOf(EventoInvalidoException.class);
    }

    private static String recurso(String caminho) {
        try (InputStream entrada = EventoVersaoRegistradaTest.class.getResourceAsStream(caminho)) {
            return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
