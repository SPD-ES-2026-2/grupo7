package br.ufg.inf.mlregistry.integrador;

import br.ufg.inf.mlregistry.comum.EventoInvalidoException;
import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import br.ufg.inf.mlregistry.comum.EventosJson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Confere cada mensagem recebida do Redis e registra o evento no log. Na entrega parcial o fluxo
 * para aqui (seção 4.6). A chamada à API de catálogo entra na entrega final.
 */
public class ProcessadorDeEventos {

    private static final Logger LOG = LoggerFactory.getLogger(ProcessadorDeEventos.class);

    /**
     * Uma mensagem que não é um evento conhecido vira aviso no log, sem exceção, para que uma
     * mensagem ruim não derrube o integrador.
     *
     * @return {@code true} se a mensagem é um evento {@code VersaoPromovida} que este integrador entende
     */
    public boolean processar(String json) {
        EventoVersaoPromovida evento;
        try {
            evento = EventosJson.ler(json);
        } catch (EventoInvalidoException e) {
            LOG.warn("Mensagem ignorada: não é um evento válido. Motivo: {}", primeiraLinha(e));
            return false;
        }
        if (!EventoVersaoPromovida.TIPO.equals(evento.tipo())) {
            LOG.warn("Evento {} ignorado: tipo {} desconhecido.", evento.eventoId(), evento.tipo());
            return false;
        }
        if (evento.versaoEsquema() != EventoVersaoPromovida.VERSAO_ESQUEMA) {
            LOG.warn("Evento {} ignorado: versão de esquema {} desconhecida. Este integrador entende a versão {}.",
                    evento.eventoId(), evento.versaoEsquema(), EventoVersaoPromovida.VERSAO_ESQUEMA);
            return false;
        }
        EventoVersaoPromovida.Dados dados = evento.dados();
        LOG.info("Evento {} recebido: execução {} da instalação {} promovida ao modelo {} ({}), "
                        + "do experimento {} no projeto {}, com {} parâmetro(s), {} métrica(s) e {} dataset(s).",
                evento.eventoId(), dados.execucaoId(), dados.instalacaoId(), dados.modeloNome(), dados.tarefa(),
                dados.experimento(), dados.projeto(), dados.parametros().size(), dados.metricas().size(),
                dados.datasets().size());
        return true;
    }

    private static String primeiraLinha(EventoInvalidoException e) {
        Throwable causa = e.getCause() != null ? e.getCause() : e;
        String mensagem = String.valueOf(causa.getMessage());
        return mensagem.lines().findFirst().orElse(mensagem);
    }
}
