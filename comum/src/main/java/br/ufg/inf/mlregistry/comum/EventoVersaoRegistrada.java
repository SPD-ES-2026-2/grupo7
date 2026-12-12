package br.ufg.inf.mlregistry.comum;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

/**
 * Evento de retorno: o integrador avisa o desktop que uma execução promovida virou versão no
 * catálogo. Vai no canal {@value #CANAL}, no sentido contrário ao do {@link EventoVersaoPromovida}.
 *
 * <p>O desktop acha a promoção pela origem ({@code instalacaoId}, {@code execucaoId}) e ignora os
 * retornos de outras instalações, que assinam o mesmo canal. Como o Pub/Sub não guarda mensagens,
 * o desktop também consulta a API ao abrir.
 *
 * @param eventoIdDaPromocao {@code eventoId} do evento de promoção que gerou a versão
 */
public record EventoVersaoRegistrada(
        String tipo,
        int versaoEsquema,
        Instant ocorridoEm,
        String eventoIdDaPromocao,
        String instalacaoId,
        long execucaoId,
        String modeloId,
        String modeloNome,
        String versaoId,
        int numero,
        Estagio estagio) {

    public static final String TIPO = "VersaoRegistrada";
    public static final int VERSAO_ESQUEMA = 1;
    /** Canal do Redis Pub/Sub em que o integrador publica e o desktop assina. */
    public static final String CANAL = "mlregistry.retorno";

    public EventoVersaoRegistrada {
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(ocorridoEm, "ocorridoEm");
        Objects.requireNonNull(instalacaoId, "instalacaoId");
        Objects.requireNonNull(versaoId, "versaoId");
        Objects.requireNonNull(estagio, "estagio");
    }

    /**
     * Retorno da promoção informada, com o instante do relógio.
     */
    public static EventoVersaoRegistrada da(EventoVersaoPromovida promocao, String modeloId, String versaoId,
            int numero, Estagio estagio, Clock relogio) {
        EventoVersaoPromovida.Dados dados = promocao.dados();
        return new EventoVersaoRegistrada(TIPO, VERSAO_ESQUEMA, relogio.instant(), promocao.eventoId(),
                dados.instalacaoId(), dados.execucaoId(), modeloId, dados.modeloNome(), versaoId, numero, estagio);
    }
}
