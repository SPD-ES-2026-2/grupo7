package br.ufg.inf.mlregistry.integrador;

import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida.DatasetDoEvento;
import br.ufg.inf.mlregistry.comum.PapelDataset;
import br.ufg.inf.mlregistry.comum.TarefaML;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Eventos de exemplo, no formato da seção 4.4, para os testes do integrador.
 */
final class EventosDeTeste {

    static final String INSTALACAO = "b51f0c7e-2d8a-4f3b-9c61-7a2e4d9f0b13";
    static final String HASH_A = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08";
    static final String HASH_B = "60303ae22b998861bce3b28f33eec1be758a213c86c93c076dbe9f558c11c752";

    private EventosDeTeste() {
    }

    static DatasetDoEvento dataset(String nome, String hash, PapelDataset papel) {
        return new DatasetDoEvento(nome, "1.0", "data/" + nome + ".parquet", null, hash, papel);
    }

    static EventoVersaoPromovida evento(long execucaoId, DatasetDoEvento... datasets) {
        EventoVersaoPromovida.Dados dados = new EventoVersaoPromovida.Dados(INSTALACAO, execucaoId, "churn",
                "baseline-xgboost", "churn-classifier", TarefaML.CLASSIFICACAO,
                "artefatos/churn-classifier/execucao-" + execucaoId + ".joblib", Map.of("max_depth", "6"),
                Map.of("auc", 0.91), List.of(datasets));
        return new EventoVersaoPromovida(UUID.randomUUID().toString(), EventoVersaoPromovida.TIPO,
                EventoVersaoPromovida.VERSAO_ESQUEMA, Instant.parse("2026-12-05T14:03:22Z"),
                EventoVersaoPromovida.ORIGEM_DESKTOP, dados);
    }
}
