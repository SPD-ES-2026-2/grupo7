package br.ufg.inf.mlregistry.api.catalogo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.ufg.inf.mlregistry.api.erro.ConflitoException;
import br.ufg.inf.mlregistry.api.erro.RecursoNaoEncontradoException;
import br.ufg.inf.mlregistry.api.erro.TransicaoInvalidaException;
import br.ufg.inf.mlregistry.comum.Estagio;
import br.ufg.inf.mlregistry.comum.PapelDataset;
import br.ufg.inf.mlregistry.comum.TarefaML;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * Regras do serviço de versões contra o MongoDB do docker compose.
 */
@DataMongoTest
@Import({IndicesDoCatalogo.class, NumeracaoDeVersoes.class, VersaoServico.class, ChavesDeMapaComPonto.class,
        RelogioDeTeste.class})
class VersaoServicoTest {

    private static final String ID_INEXISTENTE = "6750a1c2e4b0f3a1d2c3b4a5";
    private static final String HASH = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08";
    private static final OrigemRequisicao ORIGEM = new OrigemRequisicao("instalacao-a", 42L, "evento-1");

    @Autowired
    private MongoTemplate mongo;
    @Autowired
    private IndicesDoCatalogo indices;
    @Autowired
    private ModeloRepositorio modelos;
    @Autowired
    private DatasetRepositorio datasets;
    @Autowired
    private VersaoServico servico;

    private String modeloId;

    @BeforeEach
    void prepararBanco() {
        mongo.getDb().drop();
        indices.criar();
        modeloId = modelos.save(Modelo.novo("churn", TarefaML.CLASSIFICACAO, null, null, RelogioDeTeste.AGORA)).id();
    }

    @Test
    void criaVersoesEmNenhumComNumerosSeguidos() {
        Versao primeira = servico.criar(modeloId, requisicao(null, List.of()));
        Versao segunda = servico.criar(modeloId, requisicao(null, List.of()));

        assertThat(primeira.numero()).isEqualTo(1);
        assertThat(segunda.numero()).isEqualTo(2);
        assertThat(primeira.estagio()).isEqualTo(Estagio.NENHUM);
        assertThat(primeira.criadaEm()).isEqualTo(RelogioDeTeste.AGORA);
        assertThat(primeira.metricasResumo()).containsEntry("auc", 0.91);
    }

    @Test
    void guardaParametrosEMetricasComPontoNaChave() {
        VersaoRequisicao comPonto = new VersaoRequisicao("artefatos/churn.joblib", Map.of("val.auc", 0.88),
                Map.of("learning.rate", "0.1"), List.of(), null);

        String id = servico.criar(modeloId, comPonto).id();

        Versao lida = servico.buscar(id);
        assertThat(lida.metricasResumo()).containsEntry("val.auc", 0.88);
        assertThat(lida.parametros()).containsEntry("learning.rate", "0.1");
    }

    @Test
    void copiaOsDadosDoDatasetEncontradoPeloHash() {
        Dataset dataset = datasets.save(Dataset.novo("clientes", "2.1", "data/clientes.parquet", 10_000L, HASH));

        Versao versao = servico.criar(modeloId, requisicao(null, List.of(new DatasetUsado(HASH, PapelDataset.TREINO))));

        assertThat(versao.datasets())
                .containsExactly(new DatasetRef(dataset.id(), "clientes", "2.1", HASH, PapelDataset.TREINO));
    }

    @Test
    void datasetNaoCadastradoDaNaoEncontradoSemGastarNumero() {
        List<DatasetUsado> usados = List.of(new DatasetUsado(HASH, PapelDataset.TREINO));

        assertThatThrownBy(() -> servico.criar(modeloId, requisicao(null, usados)))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessageContaining(HASH);
        assertThat(ultimaVersao()).isZero();
    }

    @Test
    void origemJaRegistradaDaConflitoSemGastarNumero() {
        servico.criar(modeloId, requisicao(ORIGEM, List.of()));

        assertThatThrownBy(() -> servico.criar(modeloId, requisicao(ORIGEM, List.of())))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("42");
        assertThat(ultimaVersao()).isEqualTo(1);
    }

    @Test
    void versaoEmModeloInexistenteDaNaoEncontrado() {
        assertThatThrownBy(() -> servico.criar(ID_INEXISTENTE, requisicao(null, List.of())))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void listaAsVersoesDoModeloComFiltroOpcionalDeEstagio() {
        Versao primeira = servico.criar(modeloId, requisicao(null, List.of()));
        servico.criar(modeloId, requisicao(null, List.of()));
        servico.mudarEstagio(primeira.id(), Estagio.STAGING);

        assertThat(servico.listar(modeloId, null)).extracting(Versao::numero).containsExactly(1, 2);
        assertThat(servico.listar(modeloId, Estagio.STAGING)).extracting(Versao::numero).containsExactly(1);
    }

    @Test
    void listarVersoesDeModeloInexistenteDaNaoEncontrado() {
        assertThatThrownBy(() -> servico.listar(ID_INEXISTENTE, null))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void segueOCicloDeEstagios() {
        String id = servico.criar(modeloId, requisicao(null, List.of())).id();

        servico.mudarEstagio(id, Estagio.STAGING);
        Versao emProducao = servico.mudarEstagio(id, Estagio.PRODUCTION);

        assertThat(emProducao.estagio()).isEqualTo(Estagio.PRODUCTION);
        assertThat(servico.buscar(id).estagio()).isEqualTo(Estagio.PRODUCTION);
    }

    @Test
    void transicaoForaDoCicloDaTransicaoInvalidaENaoGrava() {
        String id = servico.criar(modeloId, requisicao(null, List.of())).id();

        assertThatThrownBy(() -> servico.mudarEstagio(id, Estagio.PRODUCTION))
                .isInstanceOf(TransicaoInvalidaException.class)
                .hasMessageContaining("NENHUM")
                .hasMessageContaining("PRODUCTION");
        assertThat(servico.buscar(id).estagio()).isEqualTo(Estagio.NENHUM);
    }

    @Test
    void mudarEstagioDeVersaoInexistenteDaNaoEncontrado() {
        assertThatThrownBy(() -> servico.mudarEstagio(ID_INEXISTENTE, Estagio.STAGING))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    private int ultimaVersao() {
        return modelos.findById(modeloId).orElseThrow().ultimaVersao();
    }

    @Test
    void buscaVersoesPelaOrigem() {
        Versao da42 = servico.criar(modeloId, requisicao(ORIGEM, List.of()));
        Versao da7 = servico.criar(modeloId, requisicao(new OrigemRequisicao("instalacao-a", 7L, "evento-7"),
                List.of()));
        servico.criar(modeloId, requisicao(new OrigemRequisicao("instalacao-b", 42L, "evento-b"), List.of()));
        servico.criar(modeloId, requisicao(null, List.of()));

        assertThat(servico.porOrigem("instalacao-a", 42L)).extracting(Versao::id).containsExactly(da42.id());
        assertThat(servico.porOrigem("instalacao-a", null)).extracting(Versao::id)
                .containsExactly(da7.id(), da42.id());
        assertThat(servico.porOrigem("instalacao-a", 99L)).isEmpty();
        assertThat(servico.porOrigem("instalacao-c", null)).isEmpty();
    }

    private static VersaoRequisicao requisicao(OrigemRequisicao origem, List<DatasetUsado> datasets) {
        return new VersaoRequisicao("artefatos/churn/execucao-42.joblib", Map.of("auc", 0.91),
                Map.of("max_depth", "6"), datasets, origem);
    }
}
