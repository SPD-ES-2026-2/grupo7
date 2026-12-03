package br.ufg.inf.mlregistry.desktop.repositorio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.ufg.inf.mlregistry.comum.PapelDataset;
import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.modelo.Dataset;
import br.ufg.inf.mlregistry.desktop.modelo.Execucao;
import br.ufg.inf.mlregistry.desktop.modelo.ExecucaoDataset;
import br.ufg.inf.mlregistry.desktop.modelo.Experimento;
import br.ufg.inf.mlregistry.desktop.modelo.Projeto;
import java.nio.file.Path;
import java.time.LocalDateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatasetRepositorioTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 3, 10, 0);
    private static final String HASH_A = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08";
    private static final String HASH_B = "60303ae22b998861bce3b28f33eec1be758a213c86c93c076dbe9f558c11c752";

    @TempDir
    Path pasta;

    private BancoSqlite banco;
    private DatasetRepositorio datasets;

    @BeforeEach
    void abrir() {
        banco = BancoSqlite.abrir(pasta.resolve("teste.db"));
        datasets = new DatasetRepositorio(banco);
    }

    @AfterEach
    void fechar() {
        banco.close();
    }

    @Test
    void hashRepetidoDizQualDatasetJaUsaOArquivo() {
        datasets.salvar(new Dataset("clientes", "1.0", "data/clientes.parquet", 10L, HASH_A));

        assertThatThrownBy(() -> datasets.salvar(new Dataset("copia", "1.0", "outra/copia.parquet", 10L, HASH_A)))
                .isInstanceOf(RegistroRepetidoException.class)
                .hasMessage("Este arquivo já está cadastrado como o dataset \"clientes\" versão 1.0.");
    }

    @Test
    void nomeEVersaoRepetidosExplicaOConflito() {
        datasets.salvar(new Dataset("clientes", "1.0", "data/clientes.parquet", 10L, HASH_A));

        assertThatThrownBy(() -> datasets.salvar(new Dataset("clientes", "1.0", "data/novo.parquet", 12L, HASH_B)))
                .isInstanceOf(RegistroRepetidoException.class)
                .hasMessage("Já existe o dataset \"clientes\" na versão 1.0.");
    }

    @Test
    void alterarSemTrocarOArquivoNaoConflitaComOProprioDataset() {
        Long id = datasets.salvar(new Dataset("clientes", "1.0", "data/clientes.parquet", null, HASH_A)).getId();
        Dataset lido = datasets.buscarPorId(id).orElseThrow();

        lido.alterar("clientes", "1.1", "data/clientes.parquet", 10L, HASH_A);
        datasets.salvar(lido);

        Dataset relido = datasets.buscarPorId(id).orElseThrow();
        assertThat(relido.getVersao()).isEqualTo("1.1");
        assertThat(relido.getNumLinhas()).isEqualTo(10L);
    }

    @Test
    void alterarParaONomeEVersaoDeOutroExplicaOConflito() {
        datasets.salvar(new Dataset("clientes", "1.0", "data/clientes.parquet", null, HASH_A));
        Long id = datasets.salvar(new Dataset("clientes", "2.0", "data/clientes2.parquet", null, HASH_B)).getId();
        Dataset lido = datasets.buscarPorId(id).orElseThrow();

        lido.alterar("clientes", "1.0", "data/clientes2.parquet", null, HASH_B);

        assertThatThrownBy(() -> datasets.salvar(lido))
                .hasMessage("Já existe o dataset \"clientes\" na versão 1.0.");
    }

    @Test
    void listaEmOrdemDeNomeEVersao() {
        datasets.salvar(new Dataset("pedidos", "1.0", "data/pedidos.parquet", null, HASH_A));
        datasets.salvar(new Dataset("clientes", "2.0", "data/clientes2.parquet", null, HASH_B));
        datasets.salvar(new Dataset("clientes", "1.0", "data/clientes.parquet", null, HASH_A.replace('9', '8')));

        assertThat(datasets.listarTodos())
                .extracting(d -> d.getNome() + " " + d.getVersao())
                .containsExactly("clientes 1.0", "clientes 2.0", "pedidos 1.0");
    }

    @Test
    void datasetUsadoPorExecucaoNaoPodeSerRemovido() {
        Dataset clientes = datasets.salvar(new Dataset("clientes", "1.0", "data/clientes.parquet", null, HASH_A));
        usarEmExecucao(clientes);

        assertThatThrownBy(() -> datasets.remover(clientes.getId()))
                .isInstanceOf(RegistroEmUsoException.class)
                .hasMessage("O dataset \"clientes\" versão 1.0 é usado por alguma execução e não pode ser removido.");
    }

    @Test
    void datasetUsadoPorExecucaoNaoTrocaDeArquivo() {
        Dataset clientes = datasets.salvar(new Dataset("clientes", "1.0", "data/clientes.parquet", null, HASH_A));
        usarEmExecucao(clientes);
        Dataset lido = datasets.buscarPorId(clientes.getId()).orElseThrow();

        lido.alterar("clientes", "1.0", "data/outro.parquet", null, HASH_B);

        assertThatThrownBy(() -> datasets.salvar(lido))
                .isInstanceOf(RegistroEmUsoException.class)
                .hasMessage("O dataset \"clientes\" versão 1.0 é usado por alguma execução e não pode trocar de arquivo."
                        + " Cadastre o arquivo novo como outra versão.");
        assertThat(datasets.buscarPorId(clientes.getId()).orElseThrow().getHashSha256()).isEqualTo(HASH_A);
    }

    @Test
    void datasetUsadoPorExecucaoPodeMudarCaminhoENomeSemTrocarOArquivo() {
        Dataset clientes = datasets.salvar(new Dataset("clientes", "1.0", "data/clientes.parquet", null, HASH_A));
        usarEmExecucao(clientes);
        Dataset lido = datasets.buscarPorId(clientes.getId()).orElseThrow();

        lido.alterar("clientes-br", "1.0", "/dados/movidos/clientes.parquet", 10L, HASH_A);
        datasets.salvar(lido);

        assertThat(datasets.buscarPorId(clientes.getId()).orElseThrow().getCaminho())
                .isEqualTo("/dados/movidos/clientes.parquet");
    }

    private void usarEmExecucao(Dataset dataset) {
        Projeto projeto = new Repositorio<>(banco, Projeto.class).salvar(new Projeto("churn", null, AGORA));
        Experimento experimento = new Repositorio<>(banco, Experimento.class)
                .salvar(new Experimento(projeto, "baseline", null));
        Execucao execucao = new Repositorio<>(banco, Execucao.class)
                .salvar(new Execucao(experimento, "xgboost", "CONCLUIDA", null, null, null));
        new Repositorio<>(banco, ExecucaoDataset.class)
                .salvar(new ExecucaoDataset(execucao, dataset, PapelDataset.TREINO));
    }
}
