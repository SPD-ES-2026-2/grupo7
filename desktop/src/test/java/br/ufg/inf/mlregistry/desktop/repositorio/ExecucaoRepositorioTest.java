package br.ufg.inf.mlregistry.desktop.repositorio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.ufg.inf.mlregistry.comum.PapelDataset;
import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.modelo.Dataset;
import br.ufg.inf.mlregistry.desktop.modelo.Execucao;
import br.ufg.inf.mlregistry.desktop.modelo.Experimento;
import br.ufg.inf.mlregistry.desktop.modelo.Metrica;
import br.ufg.inf.mlregistry.desktop.modelo.Parametro;
import br.ufg.inf.mlregistry.desktop.modelo.Projeto;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Execução gravada junto com parâmetros, métricas e datasets, numa transação só.
 */
class ExecucaoRepositorioTest {

    private static final LocalDateTime INICIO = LocalDateTime.of(2026, 12, 3, 9, 15);
    private static final String HASH_A = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08";
    private static final String HASH_B = "60303ae22b998861bce3b28f33eec1be758a213c86c93c076dbe9f558c11c752";

    @TempDir
    Path pasta;

    private BancoSqlite banco;
    private ExecucaoRepositorio execucoes;
    private Experimento baseline;
    private Experimento tuning;
    private Dataset treino;
    private Dataset validacao;

    @BeforeEach
    void abrir() {
        banco = BancoSqlite.abrir(pasta.resolve("teste.db"));
        Projeto churn = new ProjetoRepositorio(banco).salvar(new Projeto("churn", null, INICIO));
        ExperimentoRepositorio experimentos = new ExperimentoRepositorio(banco);
        baseline = experimentos.salvar(new Experimento(churn, "baseline", null));
        tuning = experimentos.salvar(new Experimento(churn, "tuning", null));
        DatasetRepositorio datasets = new DatasetRepositorio(banco);
        treino = datasets.salvar(new Dataset("clientes", "1.0", "data/treino.parquet", 800L, HASH_A));
        validacao = datasets.salvar(new Dataset("clientes", "1.0-val", "data/val.parquet", 200L, HASH_B));
        execucoes = new ExecucaoRepositorio(banco);
    }

    @AfterEach
    void fechar() {
        banco.close();
    }

    @Test
    void criaAExecucaoComParametrosMetricasEDatasets() {
        DadosExecucao dados = new DadosExecucao(baseline.getId(), "xgboost", "CONCLUIDA", INICIO,
                INICIO.plusMinutes(12), "artefatos/churn.joblib",
                Map.of("max_depth", "6", "learning_rate", "0.1"), Map.of("auc", 0.91),
                List.of(new UsoDeDataset(treino.getId(), PapelDataset.TREINO),
                        new UsoDeDataset(validacao.getId(), PapelDataset.VALIDACAO)));

        Execucao criada = execucoes.criar(dados);

        assertThat(criada.getId()).isNotNull();
        assertThat(execucoes.dados(criada.getId())).contains(dados);
    }

    @Test
    void alterarTrocaOsDetalhesPelosDoFormulario() {
        Long id = execucoes.criar(new DadosExecucao(baseline.getId(), "xgboost", "EM_ANDAMENTO", INICIO, null, null,
                Map.of("max_depth", "6", "learning_rate", "0.1"), Map.of("auc", 0.91, "f1", 0.7),
                List.of(new UsoDeDataset(treino.getId(), PapelDataset.TREINO)))).getId();
        DadosExecucao novos = new DadosExecucao(tuning.getId(), "lightgbm", "CONCLUIDA", INICIO,
                INICIO.plusHours(1), "artefatos/lgbm.txt",
                Map.of("max_depth", "8", "n_estimators", "300"), Map.of("auc", 0.93),
                List.of(new UsoDeDataset(treino.getId(), PapelDataset.TREINO),
                        new UsoDeDataset(validacao.getId(), PapelDataset.VALIDACAO)));

        execucoes.alterar(id, novos);

        assertThat(execucoes.dados(id)).contains(novos);
        assertThat(new Repositorio<>(banco, Parametro.class).listarTodos()).hasSize(2);
        assertThat(new Repositorio<>(banco, Metrica.class).listarTodos()).hasSize(1);
    }

    @Test
    void detalhesVoltamNaOrdemEmQueForamDigitados() {
        Map<String, String> parametros = new LinkedHashMap<>();
        parametros.put("subsample", "0.8");
        parametros.put("alpha", "1");
        Map<String, Double> metricas = new LinkedHashMap<>();
        metricas.put("recall", 0.6);
        metricas.put("auc", 0.9);

        Long id = execucoes.criar(new DadosExecucao(baseline.getId(), "xgboost", "CONCLUIDA", null, null, null,
                parametros, metricas, List.of())).getId();

        DadosExecucao lidos = execucoes.dados(id).orElseThrow();
        assertThat(lidos.parametros().keySet()).containsExactly("subsample", "alpha");
        assertThat(lidos.metricas().keySet()).containsExactly("recall", "auc");
    }

    @Test
    void mesmoDatasetNoMesmoPapelContaUmaVezSo() {
        UsoDeDataset uso = new UsoDeDataset(treino.getId(), PapelDataset.TREINO);

        DadosExecucao dados = new DadosExecucao(baseline.getId(), "xgboost", "CONCLUIDA", null, null, null,
                Map.of(), Map.of(), List.of(uso, uso));

        assertThat(dados.datasets()).containsExactly(uso);
    }

    @Test
    void listaComOExperimentoEOProjeto() {
        execucoes.criar(new DadosExecucao(tuning.getId(), "lightgbm", "CONCLUIDA", null, null, null,
                Map.of(), Map.of(), List.of()));

        Execucao lida = execucoes.listarComExperimento().getFirst();

        assertThat(lida.getExperimento().getNome()).isEqualTo("tuning");
        assertThat(lida.getExperimento().getProjeto().getNome()).isEqualTo("churn");
    }

    @Test
    void alterarExecucaoRemovidaAvisaQueElaNaoExisteMais() {
        Long id = execucoes.criar(new DadosExecucao(baseline.getId(), "xgboost", "CONCLUIDA", null, null, null,
                Map.of(), Map.of(), List.of())).getId();
        execucoes.remover(id);

        assertThatThrownBy(() -> execucoes.alterar(id, new DadosExecucao(baseline.getId(), "rf", "CONCLUIDA",
                null, null, null, Map.of(), Map.of(), List.of())))
                .isInstanceOf(RegistroInexistenteException.class)
                .hasMessage("Não foi possível gravar a execução: esse cadastro não existe mais. Ele pode ter sido removido.");
    }

    @Test
    void experimentoInexistenteNaoGravaNada() {
        assertThatThrownBy(() -> execucoes.criar(new DadosExecucao(999L, "xgboost", "CONCLUIDA", null, null, null,
                Map.of("max_depth", "6"), Map.of(), List.of())))
                .isInstanceOf(ReferenciaInexistenteException.class);

        assertThat(execucoes.listarTodos()).isEmpty();
    }

    @Test
    void datasetInexistenteDesfazAExecucaoInteira() {
        assertThatThrownBy(() -> execucoes.criar(new DadosExecucao(baseline.getId(), "xgboost", "CONCLUIDA", null,
                null, null, Map.of("max_depth", "6"), Map.of("auc", 0.9),
                List.of(new UsoDeDataset(999L, PapelDataset.TREINO)))))
                .isInstanceOf(ReferenciaInexistenteException.class);

        assertThat(execucoes.listarTodos()).isEmpty();
        assertThat(new Repositorio<>(banco, Parametro.class).listarTodos()).isEmpty();
    }

    @Test
    void dadosDeExecucaoInexistenteVemVazio() {
        assertThat(execucoes.dados(999L)).isEmpty();
    }
}
