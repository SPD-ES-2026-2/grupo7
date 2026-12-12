package br.ufg.inf.mlregistry.desktop.controlador;

import br.ufg.inf.mlregistry.desktop.repositorio.ExecucaoSemArtefatoException;
import br.ufg.inf.mlregistry.desktop.repositorio.ReferenciaInexistenteException;
import br.ufg.inf.mlregistry.desktop.repositorio.RegistroEmUsoException;
import br.ufg.inf.mlregistry.desktop.repositorio.RegistroInexistenteException;
import br.ufg.inf.mlregistry.desktop.repositorio.RegistroRepetidoException;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

/**
 * Peças repetidas nas telas: mensagens, confirmação, colunas de texto e combos.
 */
final class Telas {

    private static final Logger LOG = Logger.getLogger(Telas.class.getName());

    private Telas() {
    }

    static void sucesso(Label rotulo, String texto) {
        rotulo.setText(texto);
        rotulo.setStyle("-fx-text-fill: #1e6b34;");
    }

    static void erro(Label rotulo, String texto) {
        rotulo.setText(texto);
        rotulo.setStyle("-fx-text-fill: #b3261e;");
    }

    /**
     * Executa a ação da tela. Os erros que o usuário consegue corrigir viram mensagem no rótulo;
     * os outros também são registrados no log.
     *
     * @param acao o que a tela tentou fazer, como "salvar o projeto"
     * @return {@code true} se a ação terminou sem erro
     */
    static boolean tentar(Label rotulo, String acao, Runnable trabalho) {
        try {
            trabalho.run();
            return true;
        } catch (EntradaInvalidaException | RegistroRepetidoException | RegistroEmUsoException
                | RegistroInexistenteException | ReferenciaInexistenteException | ExecucaoSemArtefatoException e) {
            erro(rotulo, e.getMessage());
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Falha ao " + acao, e);
            erro(rotulo, "Não foi possível " + acao + ". Veja o log para detalhes.");
        }
        return false;
    }

    /** Pergunta antes de uma ação que não pode ser desfeita. */
    static boolean confirmar(String pergunta, String detalhe) {
        Alert alerta = new Alert(Alert.AlertType.CONFIRMATION, detalhe, ButtonType.OK, ButtonType.CANCEL);
        alerta.setTitle("Confirmar remoção");
        alerta.setHeaderText(pergunta);
        return alerta.showAndWait().filter(ButtonType.OK::equals).isPresent();
    }

    static <S> void coluna(TableColumn<S, String> coluna, Function<S, String> texto) {
        coluna.setCellValueFactory(linha -> new ReadOnlyStringWrapper(texto.apply(linha.getValue())));
    }

    /** Mostra cada item do combo, e o escolhido, com o texto informado. */
    static <T> void exibir(ComboBox<T> combo, Function<T, String> texto) {
        combo.setCellFactory(lista -> new ListCell<>() {
            @Override
            protected void updateItem(T item, boolean vazio) {
                super.updateItem(item, vazio);
                setText(vazio || item == null ? null : texto.apply(item));
            }
        });
        combo.setButtonCell(combo.getCellFactory().call(null));
    }

    /**
     * Troca as linhas da tabela mantendo escolhida a linha de mesmo id, se ela ainda existir.
     */
    static <T> void trocarItens(TableView<T> tabela, List<T> itens, Function<T, Object> id) {
        T escolhido = tabela.getSelectionModel().getSelectedItem();
        Object idEscolhido = escolhido == null ? null : id.apply(escolhido);
        tabela.getItems().setAll(itens);
        itens.stream()
                .filter(item -> idEscolhido != null && Objects.equals(id.apply(item), idEscolhido))
                .findFirst()
                .ifPresent(item -> tabela.getSelectionModel().select(item));
    }

    /**
     * Troca os itens do combo mantendo escolhido o item de mesmo id, se ele ainda existir.
     */
    static <T> void trocarItens(ComboBox<T> combo, List<T> itens, Function<T, Object> id) {
        Object escolhido = combo.getValue() == null ? null : id.apply(combo.getValue());
        combo.getItems().setAll(itens);
        escolher(combo, escolhido, id);
    }

    /** Escolhe no combo o item com o id informado; sem id, ou sem item com ele, limpa a escolha. */
    static <T> void escolher(ComboBox<T> combo, Object idProcurado, Function<T, Object> id) {
        combo.setValue(combo.getItems().stream()
                .filter(item -> idProcurado != null && Objects.equals(id.apply(item), idProcurado))
                .findFirst()
                .orElse(null));
    }
}
