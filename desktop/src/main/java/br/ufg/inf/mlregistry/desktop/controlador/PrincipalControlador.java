package br.ufg.inf.mlregistry.desktop.controlador;

import javafx.fxml.FXML;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;

/**
 * Janela principal, com uma aba por cadastro. Ao entrar numa aba, ela relê o banco, para mostrar o
 * que foi cadastrado nas outras (um projeto novo, por exemplo, aparece no combo de experimentos).
 */
public class PrincipalControlador {

    @FXML
    private TabPane abas;
    @FXML
    private Tab abaProjetos;
    @FXML
    private Tab abaExperimentos;
    @FXML
    private Tab abaExecucoes;
    @FXML
    private Tab abaDatasets;
    // Preenchidos pelo FXMLLoader a partir do fx:id de cada fx:include, com o sufixo "Controller".
    @FXML
    private ProjetoControlador projetosController;
    @FXML
    private ExperimentoControlador experimentosController;
    @FXML
    private ExecucaoControlador execucoesController;
    @FXML
    private DatasetControlador datasetsController;

    @FXML
    void initialize() {
        abas.getSelectionModel().selectedItemProperty().addListener((obs, antes, aba) -> {
            if (aba == abaProjetos) {
                projetosController.recarregar();
            } else if (aba == abaExperimentos) {
                experimentosController.recarregar();
            } else if (aba == abaExecucoes) {
                execucoesController.recarregar();
            } else if (aba == abaDatasets) {
                datasetsController.recarregar();
            }
        });
    }
}
