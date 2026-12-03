package br.ufg.inf.mlregistry.desktop.controlador;

import br.ufg.inf.mlregistry.desktop.infra.HashSha256;
import br.ufg.inf.mlregistry.desktop.modelo.Dataset;
import br.ufg.inf.mlregistry.desktop.repositorio.DatasetRepositorio;
import java.io.File;
import java.nio.file.Path;
import java.util.concurrent.Executor;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.concurrent.Task;
import java.util.Objects;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.FileChooser;

/**
 * Aba de datasets: lista, cadastra, altera e remove. O hash SHA-256 é calculado quando o arquivo é
 * escolhido, fora da thread da tela, e não pode ser digitado.
 */
public class DatasetControlador {

    private static final Logger LOG = Logger.getLogger(DatasetControlador.class.getName());

    private final DatasetRepositorio datasets;
    private final Executor calculos;
    private Task<String> calculoAtual;
    private String caminhoAnterior;
    private String hashAnterior;

    /** Id do registro mostrado no formulário; nulo quando o formulário é de um cadastro novo. */
    private Long emEdicao;

    @FXML
    private TableView<Dataset> tabela;
    @FXML
    private TableColumn<Dataset, String> colunaNome;
    @FXML
    private TableColumn<Dataset, String> colunaVersao;
    @FXML
    private TableColumn<Dataset, String> colunaLinhas;
    @FXML
    private TableColumn<Dataset, String> colunaHash;
    @FXML
    private TableColumn<Dataset, String> colunaCaminho;
    @FXML
    private TextField campoNome;
    @FXML
    private TextField campoVersao;
    @FXML
    private TextField campoLinhas;
    @FXML
    private TextField campoCaminho;
    @FXML
    private TextField campoHash;
    @FXML
    private ProgressIndicator calculando;
    @FXML
    private Button botaoSalvar;
    @FXML
    private Label mensagem;

    /**
     * @param calculos onde o hash é calculado, para a tela não travar com arquivos grandes
     */
    public DatasetControlador(DatasetRepositorio datasets, Executor calculos) {
        this.datasets = datasets;
        this.calculos = calculos;
    }

    @FXML
    void initialize() {
        Telas.coluna(colunaNome, Dataset::getNome);
        Telas.coluna(colunaVersao, Dataset::getVersao);
        Telas.coluna(colunaLinhas, d -> d.getNumLinhas() == null ? "" : String.format("%,d", d.getNumLinhas()));
        Telas.coluna(colunaHash, Dataset::getHashSha256);
        Telas.coluna(colunaCaminho, Dataset::getCaminho);
        tabela.getSelectionModel().selectedItemProperty().addListener((obs, antes, escolhido) -> {
            if (escolhido != null && !Objects.equals(escolhido.getId(), emEdicao)) {
                emEdicao = escolhido.getId();
                interromperCalculo();
                campoNome.setText(escolhido.getNome());
                campoVersao.setText(escolhido.getVersao());
                campoLinhas.setText(escolhido.getNumLinhas() == null ? "" : escolhido.getNumLinhas().toString());
                campoCaminho.setText(escolhido.getCaminho());
                campoHash.setText(escolhido.getHashSha256());
            }
        });
        recarregar();
    }

    void recarregar() {
        Telas.trocarItens(tabela, datasets.listarTodos(), Dataset::getId);
    }

    @FXML
    void novo() {
        emEdicao = null;
        interromperCalculo();
        tabela.getSelectionModel().clearSelection();
        for (TextField campo : new TextField[] {campoNome, campoVersao, campoLinhas, campoCaminho, campoHash}) {
            campo.clear();
        }
        mensagem.setText("");
        campoNome.requestFocus();
    }

    @FXML
    void escolherArquivo() {
        FileChooser seletor = new FileChooser();
        seletor.setTitle("Arquivo do dataset");
        seletor.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Parquet", "*.parquet"),
                new FileChooser.ExtensionFilter("Todos os arquivos", "*.*"));
        File escolhido = seletor.showOpenDialog(tabela.getScene().getWindow());
        if (escolhido != null) {
            calcularHash(escolhido.toPath().toAbsolutePath());
        }
    }

    private void calcularHash(Path arquivo) {
        if (calculoAtual == null) {
            caminhoAnterior = campoCaminho.getText();
            hashAnterior = campoHash.getText();
        }
        interromperCalculo();
        campoCaminho.setText(arquivo.toString());
        campoHash.clear();
        Task<String> calculo = new Task<>() {
            @Override
            protected String call() throws Exception {
                return HashSha256.de(arquivo);
            }
        };
        calculo.setOnSucceeded(evento -> {
            campoHash.setText(calculo.getValue());
            terminarCalculo();
            Telas.sucesso(mensagem, "Hash calculado.");
        });
        calculo.setOnFailed(evento -> {
            LOG.log(Level.WARNING, "Falha ao calcular o hash de " + arquivo, calculo.getException());
            // Volta ao arquivo de antes, para a falha não apagar o que já estava no formulário.
            campoCaminho.setText(caminhoAnterior);
            campoHash.setText(hashAnterior);
            terminarCalculo();
            Telas.erro(mensagem, "Não foi possível ler o arquivo " + arquivo.getFileName() + ".");
        });
        calculoAtual = calculo;
        calculando.setVisible(true);
        botaoSalvar.setDisable(true);
        mensagem.setText("Calculando o hash de " + arquivo.getFileName() + "...");
        mensagem.setStyle("");
        calculos.execute(calculo);
    }

    /** Descarta o cálculo em andamento, para o resultado dele não cair no formulário errado. */
    private void interromperCalculo() {
        if (calculoAtual != null) {
            calculoAtual.setOnSucceeded(null);
            calculoAtual.setOnFailed(null);
            calculoAtual.cancel();
            terminarCalculo();
        }
    }

    private void terminarCalculo() {
        calculoAtual = null;
        calculando.setVisible(false);
        botaoSalvar.setDisable(false);
    }

    @FXML
    void salvar() {
        boolean salvo = Telas.tentar(mensagem, "salvar o dataset", () -> {
            String nome = Campos.obrigatorio(campoNome.getText(), "o nome do dataset");
            String versao = Campos.obrigatorio(campoVersao.getText(), "a versão do dataset");
            Long linhas = Campos.contagemOpcional(campoLinhas.getText(), "o número de linhas");
            String caminho = Campos.opcional(campoCaminho.getText());
            String hash = Campos.opcional(campoHash.getText());
            if (caminho == null || hash == null) {
                throw new EntradaInvalidaException("Escolha o arquivo do dataset para calcular o hash.");
            }
            if (emEdicao == null) {
                datasets.salvar(new Dataset(nome, versao, caminho, linhas, hash));
            } else {
                Dataset dataset = datasets.buscarPorId(emEdicao).orElseThrow(() -> Campos.sumiu("dataset"));
                dataset.alterar(nome, versao, caminho, linhas, hash);
                datasets.salvar(dataset);
            }
        });
        if (salvo) {
            String nome = campoNome.getText().strip();
            novo();
            recarregar();
            Telas.sucesso(mensagem, "Dataset \"" + nome + "\" salvo.");
        }
    }

    @FXML
    void remover() {
        Dataset escolhido = tabela.getSelectionModel().getSelectedItem();
        if (escolhido == null) {
            Telas.erro(mensagem, "Escolha na tabela o dataset que quer remover.");
            return;
        }
        if (!Telas.confirmar("Remover o dataset \"" + escolhido.getNome() + "\" versão " + escolhido.getVersao() + "?",
                "O arquivo não é apagado, só o cadastro.")) {
            return;
        }
        if (Telas.tentar(mensagem, "remover o dataset", () -> datasets.remover(escolhido.getId()))) {
            novo();
            recarregar();
            Telas.sucesso(mensagem, "Dataset \"" + escolhido.getNome() + "\" removido.");
        }
    }
}
