package br.ufg.inf.mlregistry.api.catalogo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.ufg.inf.mlregistry.comum.Estagio;
import br.ufg.inf.mlregistry.comum.PapelDataset;
import br.ufg.inf.mlregistry.comum.TarefaML;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexInfo;

/**
 * Documentos, repositórios e índices do catálogo contra o MongoDB do docker compose
 * ({@code docker compose up -d} antes de rodar).
 */
@DataMongoTest
@Import({IndicesDoCatalogo.class, NumeracaoDeVersoes.class})
class CatalogoMongoTest {

    private static final Instant AGORA = Instant.parse("2026-12-03T12:00:00Z");
    private static final String HASH = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08";

    @Autowired
    private MongoTemplate mongo;
    @Autowired
    private IndicesDoCatalogo indices;
    @Autowired
    private NumeracaoDeVersoes numeracao;
    @Autowired
    private ModeloRepositorio modelos;
    @Autowired
    private VersaoRepositorio versoes;
    @Autowired
    private DatasetRepositorio datasets;

    @BeforeEach
    void limparBanco() {
        mongo.getDb().drop();
        indices.criar();
    }

    @Test
    void criaOsIndicesUnicosDaSecao43() {
        assertThat(indicesUnicos(Modelo.class)).contains("uk_modelos_nome");
        assertThat(indicesUnicos(Versao.class)).contains("uk_versoes_modelo_numero", "uk_versoes_origem");
        assertThat(indicesUnicos(Dataset.class)).contains("uk_datasets_nome_versao", "uk_datasets_hash");
    }

    @Test
    void recusaModeloComNomeRepetido() {
        modelos.save(modelo("churn-classifier"));

        assertThatThrownBy(() -> modelos.save(modelo("churn-classifier")))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void aceitaVariasVersoesSemOrigem() {
        String modeloId = modelos.save(modelo("churn-classifier")).id();

        versoes.save(versao(modeloId, 1, null));
        versoes.save(versao(modeloId, 2, null));

        assertThat(versoes.count()).isEqualTo(2);
    }

    @Test
    void recusaDuasVersoesComAMesmaOrigem() {
        String modeloId = modelos.save(modelo("churn-classifier")).id();
        versoes.save(versao(modeloId, 1, new Origem("instalacao-a", 42L, "evento-1")));

        assertThatThrownBy(() -> versoes.save(versao(modeloId, 2, new Origem("instalacao-a", 42L, "evento-2"))))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void mesmaExecucaoEmOutraInstalacaoEOutraOrigem() {
        String modeloId = modelos.save(modelo("churn-classifier")).id();

        versoes.save(versao(modeloId, 1, new Origem("instalacao-a", 42L, "evento-1")));
        versoes.save(versao(modeloId, 2, new Origem("instalacao-b", 42L, "evento-2")));

        assertThat(versoes.count()).isEqualTo(2);
    }

    @Test
    void recusaNumeroDeVersaoRepetidoNoMesmoModelo() {
        String modeloId = modelos.save(modelo("churn-classifier")).id();
        versoes.save(versao(modeloId, 1, null));

        assertThatThrownBy(() -> versoes.save(versao(modeloId, 1, null)))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void recusaDatasetComHashRepetido() {
        datasets.save(dataset("clientes", "2.1"));

        assertThatThrownBy(() -> datasets.save(dataset("clientes", "2.2")))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void gravaELeAVersaoComTudoEmbutido() {
        String modeloId = modelos.save(modelo("churn-classifier")).id();
        Versao salva = versoes.save(versao(modeloId, 1, new Origem("instalacao-a", 42L, "evento-1")));

        Versao lida = versoes.findById(salva.id()).orElseThrow();

        assertThat(lida).isEqualTo(salva);
        assertThat(lida.estagio()).isEqualTo(Estagio.NENHUM);
        assertThat(lida.metricasResumo()).containsEntry("auc", 0.91);
        assertThat(lida.datasets()).singleElement().extracting(DatasetRef::papel).isEqualTo(PapelDataset.TREINO);
        assertThat(lida.revisao()).isNotNull();
    }

    @Test
    void numeracaoIncrementaDeUmEmUm() {
        String modeloId = modelos.save(modelo("churn-classifier")).id();

        assertThat(numeracao.proximoNumero(modeloId)).hasValue(1);
        assertThat(numeracao.proximoNumero(modeloId)).hasValue(2);
        assertThat(modelos.findById(modeloId).orElseThrow().ultimaVersao()).isEqualTo(2);
    }

    @Test
    void numeracaoDeModeloInexistenteVemVazia() {
        assertThat(numeracao.proximoNumero("6750a1c2e4b0f3a1d2c3b4a5")).isEmpty();
    }

    @Test
    void consultasUsadasPelaApi() {
        String modeloId = modelos.save(modelo("churn-classifier")).id();
        versoes.save(versao(modeloId, 2, null));
        versoes.save(versao(modeloId, 1, new Origem("instalacao-a", 42L, "evento-1")));
        datasets.save(dataset("clientes", "2.1"));

        assertThat(modelos.findByNome("churn-classifier")).isPresent();
        assertThat(versoes.findByModeloIdOrderByNumeroAsc(modeloId)).extracting(Versao::numero).containsExactly(1, 2);
        assertThat(versoes.findByModeloIdAndEstagioOrderByNumeroAsc(modeloId, Estagio.NENHUM)).hasSize(2);
        assertThat(versoes.findByModeloIdAndEstagioOrderByNumeroAsc(modeloId, Estagio.PRODUCTION)).isEmpty();
        assertThat(versoes.existsByOrigemInstalacaoIdAndOrigemExecucaoId("instalacao-a", 42L)).isTrue();
        assertThat(versoes.existsByOrigemInstalacaoIdAndOrigemExecucaoId("instalacao-b", 42L)).isFalse();
        assertThat(datasets.findByHashSha256(HASH)).isPresent();
    }

    private List<String> indicesUnicos(Class<?> documento) {
        return mongo.indexOps(documento).getIndexInfo().stream()
                .filter(IndexInfo::isUnique)
                .map(IndexInfo::getName)
                .toList();
    }

    private static Modelo modelo(String nome) {
        return Modelo.novo(nome, TarefaML.CLASSIFICACAO, "Prevê cancelamento de clientes", "churn", AGORA);
    }

    private static Versao versao(String modeloId, int numero, Origem origem) {
        return Versao.nova(modeloId, numero, "artefatos/churn/execucao-42.joblib",
                Map.of("auc", 0.91), Map.of("max_depth", "6"),
                List.of(new DatasetRef("ds-1", "clientes", "2.1", HASH, PapelDataset.TREINO)),
                origem, AGORA);
    }

    private static Dataset dataset(String nome, String versao) {
        return Dataset.novo(nome, versao, "data/" + nome + ".parquet", 10_000L, HASH);
    }
}
