package br.ufg.inf.mlregistry.desktop.controlador;

import br.ufg.inf.mlregistry.desktop.modelo.Projeto;
import br.ufg.inf.mlregistry.desktop.repositorio.ProjetoRepositorio;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

/**
 * Aba de projetos: lista, cadastra, altera e remove.
 */
public class ProjetoControlador {

    private final ProjetoRepositorio repositorio;
    private final Clock relogio;

    /** Id do registro mostrado no formulário; nulo quando o formulário é de um cadastro novo. */
    private Long emEdicao;

    @FXML
    private TableView<Projeto> tabela;
    @FXML
    private TableColumn<Projeto, String> colunaNome;
    @FXML
    private TableColumn<Projeto, String> colunaDescricao;
    @FXML
    private TableColumn<Projeto, String> colunaCriadoEm;
    @FXML
    private TextField campoNome;
    @FXML
    private TextField campoDescricao;
    @FXML
    private Label mensagem;

    public ProjetoControlador(ProjetoRepositorio repositorio, Clock relogio) {
        this.repositorio = repositorio;
        this.relogio = relogio;
    }

    @FXML
    void initialize() {
        Telas.coluna(colunaNome, Projeto::getNome);
        Telas.coluna(colunaDescricao, Projeto::getDescricao);
        Telas.coluna(colunaCriadoEm, projeto -> Campos.formatar(projeto.getCriadoEm()));
        tabela.getSelectionModel().selectedItemProperty().addListener((obs, antes, escolhido) -> {
            if (escolhido != null && !Objects.equals(escolhido.getId(), emEdicao)) {
                emEdicao = escolhido.getId();
                campoNome.setText(escolhido.getNome());
                campoDescricao.setText(escolhido.getDescricao());
            }
        });
        recarregar();
    }

    void recarregar() {
        Telas.trocarItens(tabela, repositorio.listarTodos(), Projeto::getId);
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
        boolean salvo = Telas.tentar(mensagem, "salvar o projeto", () -> {
            String nome = Campos.obrigatorio(campoNome.getText(), "o nome do projeto");
            String descricao = Campos.opcional(campoDescricao.getText());
            if (emEdicao == null) {
                repositorio.salvar(new Projeto(nome, descricao, LocalDateTime.now(relogio)));
            } else {
                // Altera uma cópia lida agora, para não mexer na linha da tabela se a gravação falhar.
                Projeto projeto = repositorio.buscarPorId(emEdicao).orElseThrow(() -> Campos.sumiu("projeto"));
                projeto.alterar(nome, descricao);
                repositorio.salvar(projeto);
            }
        });
        if (salvo) {
            String nome = campoNome.getText().strip();
            novo();
            recarregar();
            Telas.sucesso(mensagem, "Projeto \"" + nome + "\" salvo.");
        }
    }

    @FXML
    void remover() {
        Projeto escolhido = tabela.getSelectionModel().getSelectedItem();
        if (escolhido == null) {
            Telas.erro(mensagem, "Escolha na tabela o projeto que quer remover.");
            return;
        }
        if (!Telas.confirmar("Remover o projeto \"" + escolhido.getNome() + "\"?",
                "Os experimentos e as execuções do projeto também serão apagados.")) {
            return;
        }
        if (Telas.tentar(mensagem, "remover o projeto", () -> repositorio.remover(escolhido.getId()))) {
            novo();
            recarregar();
            Telas.sucesso(mensagem, "Projeto \"" + escolhido.getNome() + "\" removido.");
        }
    }
}
