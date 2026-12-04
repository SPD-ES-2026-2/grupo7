package br.ufg.inf.mlregistry.desktop.controlador;

import br.ufg.inf.mlregistry.comum.TarefaML;
import java.util.Map;
import java.util.Optional;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Janela que pede o nome do modelo e a tarefa antes de promover uma execução. Os dois vão no
 * evento, mas a execução não os guarda.
 */
final class DialogoPromocao {

    private static final Map<TarefaML, String> TAREFAS = Map.of(
            TarefaML.CLASSIFICACAO, "Classificação",
            TarefaML.REGRESSAO, "Regressão",
            TarefaML.CLUSTERING, "Agrupamento (clustering)",
            TarefaML.NLP, "Linguagem natural (NLP)",
            TarefaML.VISAO, "Visão computacional",
            TarefaML.OUTRA, "Outra");

    /** O que o usuário informou na janela. */
    record Pedido(String modeloNome, TarefaML tarefa) {
    }

    private DialogoPromocao() {
    }

    /**
     * Abre a janela e espera a resposta. O botão Promover só fica ativo com o nome e a tarefa preenchidos.
     *
     * @return vazio se o usuário cancelou
     */
    static Optional<Pedido> pedir(Long execucaoId) {
        TextField campoModelo = new TextField();
        campoModelo.setId("campoModelo");
        campoModelo.setPromptText("churn-classifier");
        ComboBox<TarefaML> campoTarefa = new ComboBox<>();
        campoTarefa.setId("campoTarefa");
        campoTarefa.setPromptText("Escolha a tarefa");
        campoTarefa.setMaxWidth(Double.MAX_VALUE);
        campoTarefa.getItems().setAll(TarefaML.values());
        Telas.exibir(campoTarefa, TAREFAS::get);

        GridPane grade = new GridPane();
        grade.setHgap(8);
        grade.setVgap(8);
        grade.addRow(0, new Label("Modelo"), campoModelo);
        grade.addRow(1, new Label("Tarefa"), campoTarefa);
        GridPane.setHgrow(campoModelo, Priority.ALWAYS);

        Label explicacao = new Label("A promoção usa os dados gravados da execução: salve antes o que mudou no "
                + "formulário. Depois de promovida, a execução não pode mais ser removida.");
        explicacao.setWrapText(true);
        explicacao.setMaxWidth(420);

        Dialog<ButtonType> dialogo = new Dialog<>();
        dialogo.setTitle("Promover execução");
        dialogo.setHeaderText("Promover a execução nº " + execucaoId + " a versão de modelo?");
        ButtonType promover = new ButtonType("Promover", ButtonBar.ButtonData.OK_DONE);
        dialogo.getDialogPane().getButtonTypes().setAll(promover, ButtonType.CANCEL);
        dialogo.getDialogPane().setContent(new VBox(12, explicacao, grade));
        dialogo.getDialogPane().lookupButton(promover).disableProperty().bind(Bindings.createBooleanBinding(
                () -> campoModelo.getText().isBlank() || campoTarefa.getValue() == null,
                campoModelo.textProperty(), campoTarefa.valueProperty()));
        Platform.runLater(campoModelo::requestFocus);

        return dialogo.showAndWait()
                .filter(promover::equals)
                .map(botao -> new Pedido(campoModelo.getText().strip(), campoTarefa.getValue()));
    }
}
