package br.ufg.inf.mlregistry.desktop.controlador;

import br.ufg.inf.mlregistry.comum.PapelDataset;
import br.ufg.inf.mlregistry.desktop.controlador.TabelaChaveValor.Item;
import br.ufg.inf.mlregistry.desktop.modelo.Dataset;
import br.ufg.inf.mlregistry.desktop.modelo.Execucao;
import br.ufg.inf.mlregistry.desktop.modelo.Experimento;
import br.ufg.inf.mlregistry.desktop.modelo.StatusPromocao;
import br.ufg.inf.mlregistry.desktop.promocao.ResultadoPromocao;
import br.ufg.inf.mlregistry.desktop.promocao.CatalogoIndisponivelException;
import br.ufg.inf.mlregistry.desktop.promocao.ResultadoReenvio;
import br.ufg.inf.mlregistry.desktop.promocao.ServicoPromocao;
import br.ufg.inf.mlregistry.desktop.promocao.ServicoRetorno;
import br.ufg.inf.mlregistry.desktop.repositorio.DadosExecucao;
import br.ufg.inf.mlregistry.desktop.repositorio.DatasetRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.ExecucaoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.ExperimentoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.UsoDeDataset;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.stream.Collectors;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

/**
 * Aba de execuções: lista, cadastra, altera, remove e promove a versão de modelo. O formulário tem
 * tabelas de parâmetros, métricas e datasets usados, gravadas junto com a execução.
 */
public class ExecucaoControlador {

    private static final Map<String, String> STATUS = Map.of(
            "EM_ANDAMENTO", "Em andamento", "CONCLUIDA", "Concluída", "FALHOU", "Falhou");
    private static final List<String> ORDEM_DOS_STATUS = List.of("EM_ANDAMENTO", "CONCLUIDA", "FALHOU");
    private static final Map<PapelDataset, String> PAPEIS = Map.of(
            PapelDataset.TREINO, "Treino", PapelDataset.VALIDACAO, "Validação", PapelDataset.TESTE, "Teste");
    private static final Map<StatusPromocao, String> SITUACOES = Map.of(
            StatusPromocao.PENDENTE, "Pendente", StatusPromocao.ENVIADO, "Enviada");
    private static final Map<String, String> ESTAGIOS = Map.of(
            "NENHUM", "sem estágio", "STAGING", "Staging", "PRODUCTION", "Production", "ARCHIVED", "Archived");

    private final ExecucaoRepositorio execucoes;
    private final ExperimentoRepositorio experimentos;
    private final DatasetRepositorio datasets;
    private final ServicoPromocao promocao;
    private final ServicoRetorno retorno;
    /** Onde a promoção roda, para a espera pelo Redis não travar a tela. */
    private final Executor envios;

    /** Id da execução mostrada no formulário; nulo quando o formulário é de uma execução nova. */
    private Long emEdicao;
    /** Início e fim como estão no banco, com os segundos que o formulário não mostra. */
    private LocalDateTime inicioGravado;
    private LocalDateTime fimGravado;
    private Map<Long, Dataset> datasetsPorId = Map.of();
    private Map<Long, StatusPromocao> situacoes = Map.of();
    private Map<Long, String> estagios = Map.of();
    private TabelaChaveValor<String> parametros;
    private TabelaChaveValor<Double> metricas;

    @FXML
    private TableView<Execucao> tabela;
    @FXML
    private TableColumn<Execucao, String> colunaNumero;
    @FXML
    private TableColumn<Execucao, String> colunaExperimento;
    @FXML
    private TableColumn<Execucao, String> colunaAlgoritmo;
    @FXML
    private TableColumn<Execucao, String> colunaStatus;
    @FXML
    private TableColumn<Execucao, String> colunaInicio;
    @FXML
    private TableColumn<Execucao, String> colunaFim;
    @FXML
    private TableColumn<Execucao, String> colunaPromocao;
    @FXML
    private ComboBox<Experimento> campoExperimento;
    @FXML
    private TextField campoAlgoritmo;
    @FXML
    private ComboBox<String> campoStatus;
    @FXML
    private TextField campoInicio;
    @FXML
    private TextField campoFim;
    @FXML
    private TextField campoArtefato;
    @FXML
    private TableView<Item<String>> tabelaParametros;
    @FXML
    private TableColumn<Item<String>, String> colunaParametroNome;
    @FXML
    private TableColumn<Item<String>, String> colunaParametroValor;
    @FXML
    private TextField campoParametroNome;
    @FXML
    private TextField campoParametroValor;
    @FXML
    private TableView<Item<Double>> tabelaMetricas;
    @FXML
    private TableColumn<Item<Double>, String> colunaMetricaNome;
    @FXML
    private TableColumn<Item<Double>, String> colunaMetricaValor;
    @FXML
    private TextField campoMetricaNome;
    @FXML
    private TextField campoMetricaValor;
    @FXML
    private TableView<UsoDeDataset> tabelaDatasets;
    @FXML
    private TableColumn<UsoDeDataset, String> colunaDatasetNome;
    @FXML
    private TableColumn<UsoDeDataset, String> colunaDatasetPapel;
    @FXML
    private ComboBox<Dataset> campoDataset;
    @FXML
    private ComboBox<PapelDataset> campoPapel;
    @FXML
    private Button botaoPromover;
    @FXML
    private Button botaoReenviar;
    @FXML
    private Label mensagem;

    public ExecucaoControlador(ExecucaoRepositorio execucoes, ExperimentoRepositorio experimentos,
            DatasetRepositorio datasets, ServicoPromocao promocao, ServicoRetorno retorno, Executor envios) {
        this.execucoes = execucoes;
        this.experimentos = experimentos;
        this.datasets = datasets;
        this.promocao = promocao;
        this.retorno = retorno;
        this.envios = envios;
    }

    @FXML
    void initialize() {
        Telas.coluna(colunaNumero, execucao -> execucao.getId().toString());
        Telas.coluna(colunaExperimento, execucao -> descrever(execucao.getExperimento()));
        Telas.coluna(colunaAlgoritmo, Execucao::getAlgoritmo);
        Telas.coluna(colunaStatus, execucao -> STATUS.getOrDefault(execucao.getStatus(), execucao.getStatus()));
        Telas.coluna(colunaInicio, execucao -> Campos.formatar(execucao.getInicio()));
        Telas.coluna(colunaFim, execucao -> Campos.formatar(execucao.getFim()));
        Telas.coluna(colunaPromocao, execucao -> {
            String estagio = estagios.get(execucao.getId());
            if (estagio != null) {
                return "No catálogo (" + ESTAGIOS.getOrDefault(estagio, estagio) + ")";
            }
            StatusPromocao situacao = situacoes.get(execucao.getId());
            return situacao == null ? "" : SITUACOES.get(situacao);
        });

        Telas.exibir(campoExperimento, ExecucaoControlador::descrever);
        campoStatus.getItems().setAll(ORDEM_DOS_STATUS);
        Telas.exibir(campoStatus, status -> STATUS.getOrDefault(status, status));
        parametros = new TabelaChaveValor<>(tabelaParametros, colunaParametroNome, colunaParametroValor,
                campoParametroNome, campoParametroValor, "o nome do parâmetro",
                texto -> Campos.obrigatorio(texto, "o valor do parâmetro"), Function.identity());
        metricas = new TabelaChaveValor<>(tabelaMetricas, colunaMetricaNome, colunaMetricaValor,
                campoMetricaNome, campoMetricaValor, "o nome da métrica",
                texto -> Campos.numero(texto, "o valor da métrica"), valor -> Double.toString(valor));
        Telas.coluna(colunaDatasetNome, uso -> descrever(uso.datasetId()));
        Telas.coluna(colunaDatasetPapel, uso -> PAPEIS.get(uso.papel()));
        Telas.exibir(campoDataset, ExecucaoControlador::descrever);
        campoPapel.getItems().setAll(PapelDataset.values());
        Telas.exibir(campoPapel, PAPEIS::get);

        tabela.getSelectionModel().selectedItemProperty().addListener((obs, antes, escolhida) -> {
            if (escolhida != null && !Objects.equals(escolhida.getId(), emEdicao)
                    && !Telas.tentar(mensagem, "carregar a execução", () -> preencher(escolhida.getId()))) {
                // Sem isso, o formulário continuaria com a execução anterior e Salvar a alteraria.
                limparFormulario();
            }
        });
        recarregar();
        limparFormulario();
    }

    void recarregar() {
        Telas.trocarItens(campoExperimento, experimentos.listarComProjeto(), Experimento::getId);
        List<Dataset> todos = datasets.listarTodos();
        datasetsPorId = todos.stream().collect(Collectors.toUnmodifiableMap(Dataset::getId, Function.identity()));
        Telas.trocarItens(campoDataset, todos, Dataset::getId);
        tabelaDatasets.refresh();
        situacoes = promocao.situacaoPorExecucao();
        estagios = promocao.estagiosNoCatalogo();
        Telas.trocarItens(tabela, execucoes.listarComExperimento(), Execucao::getId);
    }

    @FXML
    void novo() {
        tabela.getSelectionModel().clearSelection();
        limparFormulario();
        mensagem.setText("");
        campoAlgoritmo.requestFocus();
    }

    @FXML
    void salvar() {
        AtomicLong numero = new AtomicLong();
        boolean salvo = Telas.tentar(mensagem, "salvar a execução", () -> {
            DadosExecucao dados = lerFormulario();
            if (emEdicao == null) {
                numero.set(execucoes.criar(dados).getId());
            } else {
                numero.set(execucoes.alterar(emEdicao, dados).getId());
            }
        });
        if (salvo) {
            novo();
            recarregar();
            Telas.sucesso(mensagem, "Execução nº " + numero.get() + " salva.");
        }
    }

    @FXML
    void remover() {
        Execucao escolhida = tabela.getSelectionModel().getSelectedItem();
        if (escolhida == null) {
            Telas.erro(mensagem, "Escolha na tabela a execução que quer remover.");
            return;
        }
        if (!Telas.confirmar("Remover a execução nº " + escolhida.getId() + "?",
                "Os parâmetros, as métricas e os vínculos com datasets da execução também serão apagados.")) {
            return;
        }
        if (Telas.tentar(mensagem, "remover a execução", () -> execucoes.remover(escolhida.getId()))) {
            novo();
            recarregar();
            Telas.sucesso(mensagem, "Execução nº " + escolhida.getId() + " removida.");
        }
    }

    /**
     * Pede o nome do modelo e a tarefa e promove a execução escolhida, numa thread à parte. A
     * promoção usa os dados gravados, não o que está no formulário.
     */
    @FXML
    void promover() {
        Execucao escolhida = tabela.getSelectionModel().getSelectedItem();
        if (escolhida == null) {
            Telas.erro(mensagem, "Escolha na tabela a execução que quer promover.");
            return;
        }
        Long id = escolhida.getId();
        if (situacoes.containsKey(id)) {
            Telas.erro(mensagem, "A execução nº " + id + " já foi promovida.");
            return;
        }
        DialogoPromocao.pedir(id).ifPresent(pedido -> promoverEmSegundoPlano(id, pedido));
    }

    /**
     * Atualiza as promoções com o catálogo e publica de novo as que ficaram pendentes, numa thread
     * à parte.
     */
    @FXML
    void reenviarPendentes() {
        reenviarEmSegundoPlano(true);
    }

    /**
     * O que o desktop faz ao abrir: busca na API o retorno que perdeu fechado e reenvia as
     * pendentes. Só deixa mensagem na tela se algo aconteceu.
     */
    public void sincronizarEReenviarAoAbrir() {
        reenviarEmSegundoPlano(false);
    }

    /** Chamado na thread da tela quando um retorno do integrador mudou alguma promoção. */
    public void aoReceberRetorno() {
        Telas.tentar(mensagem, "recarregar as execuções", this::recarregar);
    }

    /** Também ligado ao Enter nos campos, para o Enter não acionar o Salvar da execução. */
    @FXML
    void adicionarParametro(ActionEvent evento) {
        evento.consume();
        if (Telas.tentar(mensagem, "adicionar o parâmetro", parametros::adicionar)) {
            mensagem.setText("");
        }
    }

    @FXML
    void removerParametro() {
        parametros.removerEscolhido();
    }

    /** Também ligado ao Enter nos campos, para o Enter não acionar o Salvar da execução. */
    @FXML
    void adicionarMetrica(ActionEvent evento) {
        evento.consume();
        if (Telas.tentar(mensagem, "adicionar a métrica", metricas::adicionar)) {
            mensagem.setText("");
        }
    }

    @FXML
    void removerMetrica() {
        metricas.removerEscolhido();
    }

    @FXML
    void adicionarDataset() {
        if (Telas.tentar(mensagem, "adicionar o dataset", this::incluirDatasetEscolhido)) {
            mensagem.setText("");
        }
    }

    @FXML
    void removerDataset() {
        UsoDeDataset escolhido = tabelaDatasets.getSelectionModel().getSelectedItem();
        if (escolhido != null) {
            tabelaDatasets.getItems().remove(escolhido);
        }
    }

    private void promoverEmSegundoPlano(Long id, DialogoPromocao.Pedido pedido) {
        Task<ResultadoPromocao> envio = new Task<>() {
            @Override
            protected ResultadoPromocao call() {
                return promocao.promover(id, pedido.modeloNome(), pedido.tarefa());
            }
        };
        envio.setOnSucceeded(evento -> {
            botaoPromover.setDisable(false);
            // Se recarregar falhar, o erro vai para o log e o resultado da promoção ainda aparece.
            Telas.tentar(mensagem, "recarregar as execuções", this::recarregar);
            ResultadoPromocao resultado = envio.getValue();
            if (resultado.entrega() == ResultadoPromocao.Entrega.ENTREGUE) {
                Telas.sucesso(mensagem, resultado.mensagem());
            } else {
                Telas.erro(mensagem, resultado.mensagem());
            }
        });
        envio.setOnFailed(evento -> {
            botaoPromover.setDisable(false);
            Telas.tentar(mensagem, "recarregar as execuções", this::recarregar);
            Throwable falha = envio.getException();
            // Relança dentro de Telas.tentar para usar a mesma tradução de erros das outras ações.
            Telas.tentar(mensagem, "promover a execução", () -> {
                throw falha instanceof RuntimeException erro ? erro : new IllegalStateException(falha);
            });
        });
        botaoPromover.setDisable(true);
        mensagem.setText("Promovendo a execução nº " + id + "...");
        mensagem.setStyle("");
        envios.execute(envio);
    }

    /** Resultado da sincronização com o catálogo e do reenvio que vem depois dela. */
    private record Atualizacao(int sincronizadas, String falhaNoCatalogo, ResultadoReenvio reenvio) {
    }

    private void reenviarEmSegundoPlano(boolean avisarSemNovidade) {
        Task<Atualizacao> envio = new Task<>() {
            @Override
            protected Atualizacao call() {
                // Primeiro o catálogo: uma pendente que já virou versão não precisa ser reenviada.
                int sincronizadas = 0;
                String falha = null;
                try {
                    sincronizadas = retorno.sincronizar();
                } catch (CatalogoIndisponivelException e) {
                    falha = e.getMessage();
                }
                return new Atualizacao(sincronizadas, falha, promocao.reenviarPendentes());
            }
        };
        envio.setOnSucceeded(evento -> {
            botaoReenviar.setDisable(false);
            Telas.tentar(mensagem, "recarregar as execuções", this::recarregar);
            mostrar(envio.getValue(), avisarSemNovidade);
        });
        envio.setOnFailed(evento -> {
            botaoReenviar.setDisable(false);
            Throwable falha = envio.getException();
            Telas.tentar(mensagem, "reenviar as promoções pendentes", () -> {
                throw falha instanceof RuntimeException erro ? erro : new IllegalStateException(falha);
            });
        });
        botaoReenviar.setDisable(true);
        if (avisarSemNovidade) {
            mensagem.setText("Consultando o catálogo e reenviando as promoções pendentes...");
            mensagem.setStyle("");
        }
        envios.execute(envio);
    }

    private void mostrar(Atualizacao atualizacao, boolean avisarSemNovidade) {
        List<String> partes = new ArrayList<>();
        boolean problema = false;
        // Ao abrir, a API fora do ar só importa se há promoções para atualizar.
        if (atualizacao.falhaNoCatalogo() != null && (avisarSemNovidade || !situacoes.isEmpty())) {
            partes.add(atualizacao.falhaNoCatalogo()
                    + ". A versão e o estágio no catálogo podem estar desatualizados.");
            problema = true;
        } else if (atualizacao.sincronizadas() > 0) {
            partes.add(atualizacao.sincronizadas() + (atualizacao.sincronizadas() == 1
                    ? " promoção atualizada com o catálogo." : " promoções atualizadas com o catálogo."));
        }
        ResultadoReenvio reenvio = atualizacao.reenvio();
        if (reenvio.pendentes() > 0 || avisarSemNovidade && partes.isEmpty()) {
            partes.add(reenvio.mensagem());
            problema |= !reenvio.completo();
        }
        if (partes.isEmpty()) {
            return;
        }
        if (problema) {
            Telas.erro(mensagem, String.join(" ", partes));
        } else {
            Telas.sucesso(mensagem, String.join(" ", partes));
        }
    }

    private void preencher(Long id) {
        DadosExecucao dados = execucoes.dados(id).orElseThrow(() -> Campos.sumiu("registro de execução"));
        emEdicao = id;
        inicioGravado = dados.inicio();
        fimGravado = dados.fim();
        Telas.escolher(campoExperimento, dados.experimentoId(), Experimento::getId);
        campoAlgoritmo.setText(dados.algoritmo());
        campoStatus.setValue(dados.status());
        campoInicio.setText(Campos.formatar(dados.inicio()));
        campoFim.setText(Campos.formatar(dados.fim()));
        campoArtefato.setText(dados.artefatoUri());
        parametros.preencher(dados.parametros());
        metricas.preencher(dados.metricas());
        tabelaDatasets.getItems().setAll(dados.datasets());
        campoDataset.setValue(null);
    }

    private DadosExecucao lerFormulario() {
        Experimento experimento = campoExperimento.getValue();
        if (experimento == null) {
            throw new EntradaInvalidaException("Escolha o experimento da execução.");
        }
        String algoritmo = Campos.obrigatorio(campoAlgoritmo.getText(), "o algoritmo");
        if (campoStatus.getValue() == null) {
            throw new EntradaInvalidaException("Escolha o status da execução.");
        }
        LocalDateTime inicio = Campos.dataHoraOpcional(campoInicio.getText(), "o início", inicioGravado);
        LocalDateTime fim = Campos.dataHoraOpcional(campoFim.getText(), "o fim", fimGravado);
        Campos.conferirPeriodo(inicio, fim);
        if (campoDataset.getValue() != null) {
            incluirDatasetEscolhido();
        }
        return new DadosExecucao(experimento.getId(), algoritmo, campoStatus.getValue(), inicio, fim,
                Campos.opcional(campoArtefato.getText()), parametros.valores(), metricas.valores(),
                List.copyOf(tabelaDatasets.getItems()));
    }

    private void incluirDatasetEscolhido() {
        Dataset dataset = campoDataset.getValue();
        if (dataset == null) {
            throw new EntradaInvalidaException("Escolha o dataset usado na execução.");
        }
        if (campoPapel.getValue() == null) {
            throw new EntradaInvalidaException("Escolha o papel do dataset: treino, validação ou teste.");
        }
        UsoDeDataset uso = new UsoDeDataset(dataset.getId(), campoPapel.getValue());
        if (!tabelaDatasets.getItems().contains(uso)) {
            tabelaDatasets.getItems().add(uso);
        }
        campoDataset.setValue(null);
    }

    private void limparFormulario() {
        emEdicao = null;
        inicioGravado = null;
        fimGravado = null;
        campoExperimento.setValue(null);
        campoAlgoritmo.clear();
        campoStatus.setValue("CONCLUIDA");
        campoInicio.clear();
        campoFim.clear();
        campoArtefato.clear();
        parametros.preencher(Map.of());
        metricas.preencher(Map.of());
        tabelaDatasets.getItems().clear();
        campoDataset.setValue(null);
        campoPapel.setValue(PapelDataset.TREINO);
    }

    private String descrever(Long datasetId) {
        Dataset dataset = datasetsPorId.get(datasetId);
        return dataset == null ? "dataset nº " + datasetId : descrever(dataset);
    }

    private static String descrever(Dataset dataset) {
        return dataset.getNome() + " " + dataset.getVersao();
    }

    private static String descrever(Experimento experimento) {
        return experimento.getProjeto().getNome() + " / " + experimento.getNome();
    }
}
