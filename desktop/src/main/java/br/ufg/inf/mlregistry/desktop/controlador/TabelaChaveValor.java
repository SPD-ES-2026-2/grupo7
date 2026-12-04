package br.ufg.inf.mlregistry.desktop.controlador;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

/**
 * Tabela de pares nome e valor dentro de um formulário, como os parâmetros e as métricas de uma
 * execução. Os itens ficam na ordem em que foram adicionados.
 *
 * @param <V> tipo do valor
 */
final class TabelaChaveValor<V> {

    record Item<V>(String chave, V valor) {
    }

    private final TableView<Item<V>> tabela;
    private final TextField campoChave;
    private final TextField campoValor;
    private final String nomeDaChave;
    private final Function<String, V> conversor;

    /**
     * @param nomeDaChave como o nome aparece nas mensagens, como "o nome do parâmetro"
     * @param conversor   converte o texto digitado no valor; lança {@link EntradaInvalidaException}
     *                    se ele não servir
     */
    TabelaChaveValor(TableView<Item<V>> tabela, TableColumn<Item<V>, String> colunaChave,
            TableColumn<Item<V>, String> colunaValor, TextField campoChave, TextField campoValor,
            String nomeDaChave, Function<String, V> conversor, Function<V, String> formato) {
        this.tabela = tabela;
        this.campoChave = campoChave;
        this.campoValor = campoValor;
        this.nomeDaChave = nomeDaChave;
        this.conversor = conversor;
        Telas.coluna(colunaChave, Item::chave);
        Telas.coluna(colunaValor, item -> formato.apply(item.valor()));
    }

    /** Adiciona o item digitado; se o nome já estiver na tabela, troca o valor dele. */
    void adicionar() {
        String chave = Campos.obrigatorio(campoChave.getText(), nomeDaChave);
        Item<V> novo = new Item<>(chave, conversor.apply(campoValor.getText()));
        List<Item<V>> itens = tabela.getItems();
        int posicao = posicaoDe(chave);
        if (posicao >= 0) {
            itens.set(posicao, novo);
        } else {
            itens.add(novo);
        }
        limparCampos();
        campoChave.requestFocus();
    }

    void removerEscolhido() {
        Item<V> escolhido = tabela.getSelectionModel().getSelectedItem();
        if (escolhido != null) {
            tabela.getItems().remove(escolhido);
        }
    }

    void preencher(Map<String, V> valores) {
        tabela.getItems().setAll(valores.entrySet().stream()
                .map(par -> new Item<>(par.getKey(), par.getValue()))
                .toList());
        limparCampos();
    }

    /**
     * Devolve os itens na ordem da tabela. Um item digitado e ainda não adicionado entra também,
     * para não se perder ao salvar.
     */
    Map<String, V> valores() {
        if (Campos.opcional(campoChave.getText()) != null || Campos.opcional(campoValor.getText()) != null) {
            adicionar();
        }
        Map<String, V> valores = new LinkedHashMap<>();
        tabela.getItems().forEach(item -> valores.put(item.chave(), item.valor()));
        return valores;
    }

    private int posicaoDe(String chave) {
        List<Item<V>> itens = tabela.getItems();
        for (int i = 0; i < itens.size(); i++) {
            if (itens.get(i).chave().equals(chave)) {
                return i;
            }
        }
        return -1;
    }

    private void limparCampos() {
        campoChave.clear();
        campoValor.clear();
    }
}
