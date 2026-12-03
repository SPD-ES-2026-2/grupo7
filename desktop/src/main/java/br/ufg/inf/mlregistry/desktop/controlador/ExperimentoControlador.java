package br.ufg.inf.mlregistry.desktop.controlador;

import br.ufg.inf.mlregistry.desktop.modelo.Experimento;
import br.ufg.inf.mlregistry.desktop.modelo.Projeto;
import br.ufg.inf.mlregistry.desktop.repositorio.ExperimentoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.ProjetoRepositorio;
import java.util.Objects;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

/**
 * Aba de experimentos: lista, cadastra, altera e remove. Cada experimento pertence a um projeto.
 */
public class ExperimentoControlador {

    private final ExperimentoRepositorio experimentos;
    private final ProjetoRepositorio projetos;

    /** Id do registro mostrado no formulário; nulo quando o formulário é de um cadastro novo. */
    private Long emEdicao;

    @FXML
    private TableView<Experimento> tabela;
    @FXML
    private TableColumn<Experimento, String> colunaProjeto;
    @FXML
    private TableColumn<Experimento, String> colunaNome;
    @FXML
    private TableColumn<Experimento, String> colunaDescricao;
    @FXML
    private ComboBox<Projeto> campoProjeto;
    @FXML
    private TextField campoNome;
    @FXML
    private TextField campoDescricao;
    @FXML
    private Label mensagem;

    public ExperimentoControlador(ExperimentoRepositorio experimentos, ProjetoRepositorio projetos) {
        this.experimentos = experimentos;
        this.projetos = projetos;
    }

    @FXML
    void initialize() {
        Telas.coluna(colunaProjeto, experimento -> experimento.getProjeto().getNome());
        Telas.coluna(colunaNome, Experimento::getNome);
        Telas.coluna(colunaDescricao, Experimento::getDescricao);
        Telas.exibir(campoProjeto, Projeto::getNome);
        tabela.getSelectionModel().selectedItemProperty().addListener((obs, antes, escolhido) -> {
            if (escolhido != null && !Objects.equals(escolhido.getId(), emEdicao)) {
                emEdicao = escolhido.getId();
                Telas.escolher(campoProjeto, escolhido.getProjeto().getId(), Projeto::getId);
                campoNome.setText(escolhido.getNome());
                campoDescricao.setText(escolhido.getDescricao());
            }
        });
        recarregar();
    }

    void recarregar() {
        Telas.trocarItens(campoProjeto, projetos.listarTodos(), Projeto::getId);
        Telas.trocarItens(tabela, experimentos.listarComProjeto(), Experimento::getId);
    }

    @FXML
    void novo() {
        emEdicao = null;
        tabela.getSelectionModel().clearSelection();
        campoNome.clear();
        campoDescricao.clear();
        mensagem.setText("");
        campoNome.requestFocus();
    }

    @FXML
    void salvar() {
        boolean salvo = Telas.tentar(mensagem, "salvar o experimento", () -> {
            Projeto projeto = campoProjeto.getValue();
            if (projeto == null) {
                throw new EntradaInvalidaException("Escolha o projeto do experimento.");
            }
            String nome = Campos.obrigatorio(campoNome.getText(), "o nome do experimento");
            String descricao = Campos.opcional(campoDescricao.getText());
            if (emEdicao == null) {
                experimentos.salvar(new Experimento(projeto, nome, descricao));
            } else {
                Experimento experimento = experimentos.buscarPorId(emEdicao)
                        .orElseThrow(() -> Campos.sumiu("experimento"));
                experimento.alterar(projeto, nome, descricao);
                experimentos.salvar(experimento);
            }
        });
        if (salvo) {
            String nome = campoNome.getText().strip();
            novo();
            recarregar();
            Telas.sucesso(mensagem, "Experimento \"" + nome + "\" salvo.");
        }
    }

    @FXML
    void remover() {
        Experimento escolhido = tabela.getSelectionModel().getSelectedItem();
        if (escolhido == null) {
            Telas.erro(mensagem, "Escolha na tabela o experimento que quer remover.");
            return;
        }
        if (!Telas.confirmar("Remover o experimento \"" + escolhido.getNome() + "\"?",
                "As execuções do experimento também serão apagadas.")) {
            return;
        }
        if (Telas.tentar(mensagem, "remover o experimento", () -> experimentos.remover(escolhido.getId()))) {
            novo();
            recarregar();
            Telas.sucesso(mensagem, "Experimento \"" + escolhido.getNome() + "\" removido.");
        }
    }
}
