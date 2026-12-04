package br.ufg.inf.mlregistry.api.catalogo;

import br.ufg.inf.mlregistry.comum.Estagio;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Versão de um modelo. Métricas, parâmetros, datasets e origem ficam embutidos, para a versão ser
 * lida e gravada de uma vez só.
 *
 * @param origem  execução do desktop que gerou a versão; {@code null} quando cadastrada direto na API
 * @param revisao controle de concorrência otimista do Spring Data
 */
@Document("versoes")
public record Versao(
        @Id String id,
        String modeloId,
        int numero,
        Estagio estagio,
        String artefatoUri,
        Map<String, Double> metricasResumo,
        Map<String, String> parametros,
        List<DatasetRef> datasets,
        Origem origem,
        Instant criadaEm,
        @Version Long revisao) {

    public Versao {
        Objects.requireNonNull(modeloId, "modeloId");
        Objects.requireNonNull(estagio, "estagio");
        Objects.requireNonNull(criadaEm, "criadaEm");
        metricasResumo = metricasResumo == null ? Map.of() : Map.copyOf(metricasResumo);
        parametros = parametros == null ? Map.of() : Map.copyOf(parametros);
        datasets = datasets == null ? List.of() : List.copyOf(datasets);
    }

    /** Cria uma versão nova, sempre no estágio {@link Estagio#NENHUM}. */
    public static Versao nova(String modeloId, int numero, String artefatoUri, Map<String, Double> metricasResumo,
            Map<String, String> parametros, List<DatasetRef> datasets, Origem origem, Instant criadaEm) {
        return new Versao(null, modeloId, numero, Estagio.NENHUM, artefatoUri, metricasResumo, parametros,
                datasets, origem, criadaEm, null);
    }

    /** Usado pelo Spring Data para devolver o documento com o id gerado. */
    public Versao withId(String novoId) {
        return new Versao(novoId, modeloId, numero, estagio, artefatoUri, metricasResumo, parametros, datasets,
                origem, criadaEm, revisao);
    }

    /** Cópia no estágio de destino; a regra de transição fica com quem chama. */
    public Versao withEstagio(Estagio novoEstagio) {
        return new Versao(id, modeloId, numero, novoEstagio, artefatoUri, metricasResumo, parametros, datasets,
                origem, criadaEm, revisao);
    }

    /** Usado pelo Spring Data para atualizar a revisão a cada gravação. */
    public Versao withRevisao(Long novaRevisao) {
        return new Versao(id, modeloId, numero, estagio, artefatoUri, metricasResumo, parametros, datasets,
                origem, criadaEm, novaRevisao);
    }
}
