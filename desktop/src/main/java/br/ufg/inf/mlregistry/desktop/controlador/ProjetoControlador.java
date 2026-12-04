package br.ufg.inf.mlregistry.desktop.controlador;

import br.ufg.inf.mlregistry.desktop.modelo.Projeto;
import br.ufg.inf.mlregistry.desktop.repositorio.NomeRepetidoException;
import br.ufg.inf.mlregistry.desktop.repositorio.ProjetoRepositorio;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

/**
 * Controlador da tela de projetos: lista os projetos e cadastra novos.
 */
public class ProjetoControlador {

    private static final Logger LOG = Logger.getLogger(ProjetoControlador.class.getName());
    private static final DateTimeFormatter FORMATO_DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ProjetoRepositorio repositorio;
    private final Clock relogio;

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
        colunaNome.setCellValueFactory(linha -> new ReadOnlyStringWrapper(linha.getValue().getNome()));
        colunaDescricao.setCellValueFactory(linha -> new ReadOnlyStringWrapper(linha.getValue().getDescricao()));
        colunaCriadoEm.setCellValueFactory(
                linha -> new ReadOnlyStringWrapper(linha.getValue().getCriadoEm().format(FORMATO_DATA)));
        recarregar();
    }

    @FXML
    void salvar() {
        String nome = textoOuVazio(campoNome);
        if (nome.isEmpty()) {
            mostrar("Informe o nome do projeto.", true);
            return;
        }
        String descricao = textoOuVazio(campoDescricao);
        try {
            repositorio.salvar(new Projeto(nome, descricao.isEmpty() ? null : descricao, LocalDateTime.now(relogio)));
            campoNome.clear();
            campoDescricao.clear();
            mostrar("Projeto \"" + nome + "\" salvo.", false);
            recarregar();
        } catch (NomeRepetidoException e) {
            mostrar(e.getMessage(), true);
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Falha ao salvar o projeto " + nome, e);
            mostrar("Não foi possível salvar o projeto. Veja o log para detalhes.", true);
        }
    }

    private void recarregar() {
        tabela.setItems(FXCollections.observableArrayList(repositorio.listarTodos()));
    }

    private void mostrar(String texto, boolean erro) {
        mensagem.setText(texto);
        mensagem.setStyle(erro ? "-fx-text-fill: #b3261e;" : "-fx-text-fill: #1e6b34;");
    }

    private static String textoOuVazio(TextField campo) {
        return campo.getText() == null ? "" : campo.getText().strip();
    }
}
