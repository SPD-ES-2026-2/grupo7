package br.ufg.inf.mlregistry.desktop.repositorio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.ufg.inf.mlregistry.comum.PapelDataset;
import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.modelo.Dataset;
import br.ufg.inf.mlregistry.desktop.modelo.Execucao;
import br.ufg.inf.mlregistry.desktop.modelo.ExecucaoDataset;
import br.ufg.inf.mlregistry.desktop.modelo.Experimento;
import br.ufg.inf.mlregistry.desktop.modelo.Metrica;
import br.ufg.inf.mlregistry.desktop.modelo.Parametro;
import br.ufg.inf.mlregistry.desktop.modelo.Projeto;
import br.ufg.inf.mlregistry.desktop.modelo.Promocao;
import java.nio.file.Path;
import java.time.LocalDateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Repositório genérico sobre um SQLite temporário: CRUD, unicidade, chave estrangeira e cascata.
 */
class RepositorioTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 3, 10, 0);
    private static final String HASH_A = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08";
    private static final String HASH_B = "60303ae22b998861bce3b28f33eec1be758a213c86c93c076dbe9f558c11c752";

    @TempDir
    Path pasta;

    private BancoSqlite banco;
    private Repositorio<Projeto, Long> projetos;
    private Repositorio<Experimento, Long> experimentos;
    private Repositorio<Execucao, Long> execucoes;
    private Repositorio<Parametro, Long> parametros;
    private Repositorio<Metrica, Long> metricas;
    private Repositorio<Dataset, Long> datasets;
    private Repositorio<ExecucaoDataset, Long> vinculos;
    private Repositorio<Promocao, Long> promocoes;

    @BeforeEach
    void abrir() {
        banco = BancoSqlite.abrir(pasta.resolve("teste.db"));
        projetos = new Repositorio<>(banco, Projeto.class);
        experimentos = new Repositorio<>(banco, Experimento.class);
        execucoes = new Repositorio<>(banco, Execucao.class);
        parametros = new Repositorio<>(banco, Parametro.class);
        metricas = new Repositorio<>(banco, Metrica.class);
        datasets = new Repositorio<>(banco, Dataset.class);
        vinculos = new Repositorio<>(banco, ExecucaoDataset.class);
        promocoes = new Repositorio<>(banco, Promocao.class);
    }

    @AfterEach
    void fechar() {
        banco.close();
    }

    @Test
    void salvaRegistroNovoComIdGerado() {
        Projeto salvo = projetos.salvar(new Projeto("churn", null, AGORA));

        assertThat(salvo.getId()).isNotNull();
        assertThat(projetos.buscarPorId(salvo.getId())).get().extracting(Projeto::getNome).isEqualTo("churn");
    }

    @Test
    void buscarIdInexistenteDevolveVazio() {
        assertThat(projetos.buscarPorId(999L)).isEmpty();
    }

    @Test
    void alteraRegistroJaGravado() {
        Projeto projeto = projetos.salvar(new Projeto("churn", null, AGORA));

        projeto.alterar("churn-v2", "Previsão de cancelamento");
        projetos.salvar(projeto);

        assertThat(projetos.listarTodos()).singleElement()
                .extracting(Projeto::getNome, Projeto::getDescricao)
                .containsExactly("churn-v2", "Previsão de cancelamento");
    }

    @Test
    void removerDizSeHaviaRegistro() {
        Long id = projetos.salvar(new Projeto("churn", null, AGORA)).getId();

        assertThat(projetos.remover(id)).isTrue();
        assertThat(projetos.remover(id)).isFalse();
        assertThat(projetos.listarTodos()).isEmpty();
    }

    @Test
    void listaPorAtributoEmOrdemDeId() {
        Execucao primeira = novaExecucao("churn", "baseline");
        Execucao segunda = execucoes.salvar(new Execucao(primeira.getExperimento(), "random-forest", "CONCLUIDA",
                AGORA, null, null));
        parametros.salvar(new Parametro(primeira, "max_depth", "6"));
        parametros.salvar(new Parametro(segunda, "n_estimators", "200"));
        parametros.salvar(new Parametro(primeira, "eta", "0.1"));

        assertThat(parametros.listarPor("execucao", primeira))
                .extracting(Parametro::getChave).containsExactly("max_depth", "eta");
    }

    @Test
    void listarPorValorNuloTrazOsRegistrosSemValor() {
        projetos.salvar(new Projeto("churn", null, AGORA));
        projetos.salvar(new Projeto("fraude", "Detecção de fraude", AGORA));

        assertThat(projetos.listarPor("descricao", null)).extracting(Projeto::getNome).containsExactly("churn");
    }

    @Test
    void salvarAlteracaoDeRegistroJaRemovidoDaRegistroInexistente() {
        Projeto projeto = projetos.salvar(new Projeto("churn", null, AGORA));
        projetos.remover(projeto.getId());
        projeto.alterar("churn-v2", null);

        assertThatThrownBy(() -> projetos.salvar(projeto))
                .isInstanceOf(RegistroInexistenteException.class);
    }

    @Test
    void listarPorAtributoQueNaoExisteDaErro() {
        assertThatThrownBy(() -> parametros.listarPor("inexistente", "x"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void recusaExperimentoRepetidoNoMesmoProjeto() {
        Projeto projeto = projetos.salvar(new Projeto("churn", null, AGORA));
        experimentos.salvar(new Experimento(projeto, "baseline", null));

        assertThatThrownBy(() -> experimentos.salvar(new Experimento(projeto, "baseline", "outro")))
                .isInstanceOf(RegistroRepetidoException.class);
    }

    @Test
    void aceitaOMesmoNomeDeExperimentoEmProjetosDiferentes() {
        Projeto churn = projetos.salvar(new Projeto("churn", null, AGORA));
        Projeto fraude = projetos.salvar(new Projeto("fraude", null, AGORA));

        experimentos.salvar(new Experimento(churn, "baseline", null));
        experimentos.salvar(new Experimento(fraude, "baseline", null));

        assertThat(experimentos.listarTodos()).hasSize(2);
    }

    @Test
    void recusaParametroEMetricaRepetidosNaMesmaExecucao() {
        Execucao execucao = novaExecucao("churn", "baseline");
        parametros.salvar(new Parametro(execucao, "max_depth", "6"));
        metricas.salvar(new Metrica(execucao, "auc", 0.91));

        assertThatThrownBy(() -> parametros.salvar(new Parametro(execucao, "max_depth", "8")))
                .isInstanceOf(RegistroRepetidoException.class);
        assertThatThrownBy(() -> metricas.salvar(new Metrica(execucao, "auc", 0.93)))
                .isInstanceOf(RegistroRepetidoException.class);
    }

    @Test
    void recusaDatasetComHashOuNomeEVersaoRepetidos() {
        datasets.salvar(new Dataset("clientes", "2.1", "data/clientes.parquet", 10_000L, HASH_A));

        assertThatThrownBy(() -> datasets.salvar(new Dataset("clientes", "2.2", "data/c.parquet", 10L, HASH_A)))
                .isInstanceOf(RegistroRepetidoException.class);
        assertThatThrownBy(() -> datasets.salvar(new Dataset("clientes", "2.1", "data/c.parquet", 10L, HASH_B)))
                .isInstanceOf(RegistroRepetidoException.class);
    }

    @Test
    void referenciaAProjetoApagadoDaReferenciaInexistente() {
        Projeto projeto = projetos.salvar(new Projeto("churn", null, AGORA));
        projetos.remover(projeto.getId());

        assertThatThrownBy(() -> experimentos.salvar(new Experimento(projeto, "baseline", null)))
                .isInstanceOf(ReferenciaInexistenteException.class);
    }

    @Test
    void naoRemoveDatasetUsadoPorUmaExecucao() {
        Execucao execucao = novaExecucao("churn", "baseline");
        Dataset dataset = datasets.salvar(new Dataset("clientes", "2.1", "data/clientes.parquet", 10_000L, HASH_A));
        vinculos.salvar(new ExecucaoDataset(execucao, dataset, PapelDataset.TREINO));

        assertThatThrownBy(() -> datasets.remover(dataset.getId()))
                .isInstanceOf(RegistroEmUsoException.class);
        assertThat(datasets.buscarPorId(dataset.getId())).isPresent();
    }

    @Test
    void removerAExecucaoLiberaODataset() {
        Execucao execucao = novaExecucao("churn", "baseline");
        Dataset dataset = datasets.salvar(new Dataset("clientes", "2.1", "data/clientes.parquet", 10_000L, HASH_A));
        vinculos.salvar(new ExecucaoDataset(execucao, dataset, PapelDataset.TREINO));

        execucoes.remover(execucao.getId());

        assertThat(vinculos.listarTodos()).isEmpty();
        assertThat(datasets.remover(dataset.getId())).isTrue();
    }

    @Test
    void removerOProjetoApagaTudoQueDependeDeleMenosODataset() {
        Execucao execucao = novaExecucao("churn", "baseline");
        parametros.salvar(new Parametro(execucao, "max_depth", "6"));
        metricas.salvar(new Metrica(execucao, "auc", 0.91));
        Dataset dataset = datasets.salvar(new Dataset("clientes", "2.1", "data/clientes.parquet", 10_000L, HASH_A));
        vinculos.salvar(new ExecucaoDataset(execucao, dataset, PapelDataset.TREINO));
        promocoes.salvar(new Promocao(execucao, "evento-1", "{}", AGORA));

        projetos.remover(execucao.getExperimento().getProjeto().getId());

        assertThat(experimentos.listarTodos()).isEmpty();
        assertThat(execucoes.listarTodos()).isEmpty();
        assertThat(parametros.listarTodos()).isEmpty();
        assertThat(metricas.listarTodos()).isEmpty();
        assertThat(vinculos.listarTodos()).isEmpty();
        assertThat(promocoes.listarTodos()).isEmpty();
        assertThat(datasets.listarTodos()).hasSize(1);
    }

    private Execucao novaExecucao(String nomeProjeto, String nomeExperimento) {
        Projeto projeto = projetos.salvar(new Projeto(nomeProjeto, null, AGORA));
        Experimento experimento = experimentos.salvar(new Experimento(projeto, nomeExperimento, null));
        return execucoes.salvar(new Execucao(experimento, "xgboost", "CONCLUIDA", AGORA, AGORA.plusMinutes(5),
                "artefatos/churn.joblib"));
    }
}
