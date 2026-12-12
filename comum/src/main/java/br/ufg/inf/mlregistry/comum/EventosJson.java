package br.ufg.inf.mlregistry.comum;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Converte os eventos canônicos de e para JSON, com a mesma configuração no desktop e no integrador.
 */
public final class EventosJson {

    private static final JsonMapper MAPPER = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();

    private EventosJson() {
    }

    /**
     * Escreve o evento em JSON, com datas em ISO-8601.
     *
     * @throws EventoInvalidoException se o evento não puder ser serializado
     */
    public static String escrever(EventoVersaoPromovida evento) {
        return escreverQualquer(evento);
    }

    /**
     * Escreve o evento de retorno em JSON, com datas em ISO-8601.
     *
     * @throws EventoInvalidoException se o evento não puder ser serializado
     */
    public static String escrever(EventoVersaoRegistrada evento) {
        return escreverQualquer(evento);
    }

    /**
     * Lê um evento a partir do JSON. Campos desconhecidos são ignorados, para que um integrador
     * antigo aceite eventos com campos novos.
     *
     * @throws EventoInvalidoException se o JSON for inválido, for {@code null} ou faltar um campo obrigatório
     */
    public static EventoVersaoPromovida ler(String json) {
        return lerQualquer(json, EventoVersaoPromovida.class);
    }

    /**
     * Lê um evento de retorno a partir do JSON, com as mesmas regras de {@link #ler(String)}.
     *
     * @throws EventoInvalidoException se o JSON for inválido, for {@code null} ou faltar um campo obrigatório
     */
    public static EventoVersaoRegistrada lerRetorno(String json) {
        return lerQualquer(json, EventoVersaoRegistrada.class);
    }

    private static String escreverQualquer(Object evento) {
        try {
            return MAPPER.writeValueAsString(evento);
        } catch (JacksonException e) {
            throw new EventoInvalidoException("Não foi possível escrever o evento em JSON", e);
        }
    }

    private static <T> T lerQualquer(String json, Class<T> tipo) {
        T evento;
        try {
            evento = MAPPER.readValue(json, tipo);
        } catch (JacksonException e) {
            throw new EventoInvalidoException("JSON de evento inválido", e);
        }
        // O Jackson lê o literal null como objeto nulo, sem erro.
        if (evento == null) {
            throw new EventoInvalidoException("JSON de evento vazio", null);
        }
        return evento;
    }
}
