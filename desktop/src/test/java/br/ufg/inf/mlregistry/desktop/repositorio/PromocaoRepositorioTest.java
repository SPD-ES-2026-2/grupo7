package br.ufg.inf.mlregistry.desktop.repositorio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;

import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida.DatasetDoEvento;
import br.ufg.inf.mlregistry.comum.EventosJson;
import br.ufg.inf.mlregistry.comum.PapelDataset;
import br.ufg.inf.mlregistry.comum.TarefaML;
import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.modelo.Dataset;
import br.ufg.inf.mlregistry.desktop.modelo.Experimento;
import br.ufg.inf.mlregistry.desktop.modelo.Projeto;
import br.ufg.inf.mlregistry.desktop.modelo.Promocao;
import br.ufg.inf.mlregistry.desktop.modelo.StatusPromocao;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Promoção gravada em {@code promocao} com o evento completo, antes de qualquer publicação.
 */
class PromocaoRepositorioTest {

    private static final Instant AGORA = Instant.parse("2026-12-05T14:03:22Z");
    private static final Clock RELOGIO = Clock.fixed(AGORA, ZoneOffset.UTC);
    private static final String HASH_A = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08";
    private static final String HASH_B = "60303ae22b998861bce3b28f33eec1be758a213c86c93c076dbe9f558c11c752";

    @TempDir
    Path pasta;

    private BancoSqlite banco;
    private String instalacaoId;
    private Projeto churn;
    private Experimento baseline;
    private Dataset treino;
    private Dataset validacao;
    private ExecucaoRepositorio execucoes;
    private PromocaoRepositorio promocoes;

    @BeforeEach
    void abrir() {
        banco = BancoSqlite.abrir(pasta.resolve("teste.db"));
        instalacaoId = new InstalacaoRepositorio(banco, RELOGIO).atual().getId();
        churn = new ProjetoRepositorio(banco).salvar(new Projeto("churn", null, LocalDateTime.now(RELOGIO)));
        baseline = new ExperimentoRepositorio(banco).salvar(new Experimento(churn, "baseline-xgboost", null));
        DatasetRepositorio datasets = new DatasetRepositorio(banco);
        treino = datasets.salvar(new Dataset("clientes", "2.1", "data/clientes_v2_1.parquet", 10_000L, HASH_A));
        validacao = datasets.salvar(new Dataset("clientes", "2.1-val", "data/val.parquet", null, HASH_B));
        execucoes = new ExecucaoRepositorio(banco);
        promocoes = new PromocaoRepositorio(banco, instalacaoId, RELOGIO);
    }

    @AfterEach
    void fechar() {
        banco.close();
    }

    @Test
    void gravaAPromocaoComoPendenteComOEventoCompleto() {
        Long id = execucoes.criar(new DadosExecucao(baseline.getId(), "xgboost", "CONCLUIDA", null, null,
                "artefatos/churn.joblib", Map.of("max_depth", "6", "learning_rate", "0.1"), Map.of("auc", 0.91),
                List.of(new UsoDeDataset(treino.getId(), PapelDataset.TREINO),
                        new UsoDeDataset(validacao.getId(), PapelDataset.VALIDACAO)))).getId();

        Promocao promocao = promocoes.registrar(id, "churn-classifier", TarefaML.CLASSIFICACAO);

        assertThat(promocao.getStatus()).isEqualTo(StatusPromocao.PENDENTE);
        assertThat(promocao.getCriadaEm()).isEqualTo(LocalDateTime.now(RELOGIO));
        EventoVersaoPromovida evento = EventosJson.ler(promocao.getEventoJson());
        assertThat(evento.eventoId()).isEqualTo(promocao.getEventoId());
        assertThat(evento.tipo()).isEqualTo(EventoVersaoPromovida.TIPO);
        assertThat(evento.ocorridoEm()).isEqualTo(AGORA);
        assertThat(evento.dados()).isEqualTo(new EventoVersaoPromovida.Dados(instalacaoId, id, "churn",
                "baseline-xgboost", "churn-classifier", TarefaML.CLASSIFICACAO, "artefatos/churn.joblib",
                Map.of("max_depth", "6", "learning_rate", "0.1"), Map.of("auc", 0.91),
                List.of(new DatasetDoEvento("clientes", "2.1", "data/clientes_v2_1.parquet", 10_000L, HASH_A,
                                PapelDataset.TREINO),
                        new DatasetDoEvento("clientes", "2.1-val", "data/val.parquet", null, HASH_B,
                                PapelDataset.VALIDACAO))));
        assertThat(promocoes.situacaoPorExecucao()).containsExactly(entry(id, StatusPromocao.PENDENTE));
    }

    @Test
    void mesmaExecucaoNaoEPromovidaDuasVezes() {
        Long id = execucaoSimples();
        promocoes.registrar(id, "churn-classifier", TarefaML.CLASSIFICACAO);

        assertThatThrownBy(() -> promocoes.registrar(id, "outro-modelo", TarefaML.REGRESSAO))
                .isInstanceOf(RegistroRepetidoException.class)
                .hasMessage("A execução nº " + id + " já foi promovida.");
        assertThat(promocoes.listarTodos()).hasSize(1);
    }

    @Test
    void execucaoRemovidaNaoEPromovida() {
        assertThatThrownBy(() -> promocoes.registrar(999L, "churn-classifier", TarefaML.CLASSIFICACAO))
                .isInstanceOf(RegistroInexistenteException.class)
                .hasMessage("Não foi possível promover a execução nº 999: ela não existe mais. "
                        + "Ela pode ter sido removida.");
        assertThat(promocoes.listarTodos()).isEmpty();
    }

    @Test
    void execucaoSemArtefatoNaoEPromovida() {
        Long semArtefato = execucaoComArtefato(null);
        Long emBranco = execucaoComArtefato("  ");

        assertThatThrownBy(() -> promocoes.registrar(semArtefato, "churn-classifier", TarefaML.CLASSIFICACAO))
                .isInstanceOf(ExecucaoSemArtefatoException.class)
                .hasMessageStartingWith("A execução nº " + semArtefato + " não tem URI de artefato.");
        assertThatThrownBy(() -> promocoes.registrar(emBranco, "churn-classifier", TarefaML.CLASSIFICACAO))
                .isInstanceOf(ExecucaoSemArtefatoException.class);
        assertThat(promocoes.listarTodos()).isEmpty();
    }

    @Test
    void marcarEnviadaTrocaASituacao() {
        Long id = execucaoSimples();
        Promocao promocao = promocoes.registrar(id, "churn-classifier", TarefaML.CLASSIFICACAO);

        promocoes.marcarEnviada(promocao.getId());

        assertThat(promocoes.situacaoPorExecucao()).containsExactly(entry(id, StatusPromocao.ENVIADO));
    }

    @Test
    void pendentesVemDaMaisAntigaParaAMaisNovaSemAsEnviadas() {
        Long primeira = execucaoSimples();
        Long enviada = execucaoSimples();
        Long terceira = execucaoSimples();
        promocoes.registrar(primeira, "churn-classifier", TarefaML.CLASSIFICACAO);
        promocoes.marcarEnviada(promocoes.registrar(enviada, "churn-classifier", TarefaML.CLASSIFICACAO).getId());
        promocoes.registrar(terceira, "churn-classifier", TarefaML.CLASSIFICACAO);

        assertThat(promocoes.pendentes()).extracting(promocao -> promocao.getExecucao().getId())
                .containsExactly(primeira, terceira);
    }

    @Test
    void registrarNoCatalogoGravaVersaoEstagioEMarcaEnviada() {
        Long id = execucaoSimples();
        promocoes.registrar(id, "churn-classifier", TarefaML.CLASSIFICACAO);

        assertThat(promocoes.registrarNoCatalogo(id, "v1", "NENHUM")).isTrue();

        Promocao gravada = promocoes.listarTodos().getFirst();
        assertThat(gravada.getStatus()).isEqualTo(StatusPromocao.ENVIADO);
        assertThat(gravada.getVersaoIdCatalogo()).isEqualTo("v1");
        assertThat(gravada.getEstagioCatalogo()).isEqualTo("NENHUM");
        assertThat(promocoes.estagiosNoCatalogo()).containsExactly(entry(id, "NENHUM"));
    }

    @Test
    void registrarNoCatalogoDizSeAlgoMudou() {
        Long id = execucaoSimples();
        promocoes.registrar(id, "churn-classifier", TarefaML.CLASSIFICACAO);
        promocoes.registrarNoCatalogo(id, "v1", "NENHUM");

        assertThat(promocoes.registrarNoCatalogo(id, "v1", "NENHUM")).isFalse();
        assertThat(promocoes.registrarNoCatalogo(id, "v1", "STAGING")).isTrue();
        assertThat(promocoes.estagiosNoCatalogo()).containsExactly(entry(id, "STAGING"));
    }

    @Test
    void registrarNoCatalogoSemPromocaoNaoMudaNada() {
        Long semPromocao = execucaoSimples();

        assertThat(promocoes.registrarNoCatalogo(semPromocao, "v1", "NENHUM")).isFalse();
        assertThat(promocoes.registrarNoCatalogo(999L, "v1", "NENHUM")).isFalse();
        assertThat(promocoes.estagiosNoCatalogo()).isEmpty();
    }

    @Test
    void situacaoSoTrazAsExecucoesPromovidas() {
        Long promovida = execucaoSimples();
        execucaoSimples();

        promocoes.registrar(promovida, "churn-classifier", TarefaML.CLASSIFICACAO);

        assertThat(promocoes.situacaoPorExecucao()).containsOnlyKeys(promovida);
    }

    @Test
    void execucaoPromovidaNaoPodeSerRemovida() {
        Long id = execucaoSimples();
        promocoes.registrar(id, "churn-classifier", TarefaML.CLASSIFICACAO);

        assertThatThrownBy(() -> execucoes.remover(id))
                .isInstanceOf(RegistroEmUsoException.class)
                .hasMessage("A execução nº " + id + " foi promovida a versão do catálogo e não pode ser removida.");
        assertThat(execucoes.buscarPorId(id)).isPresent();
        assertThat(promocoes.listarTodos()).hasSize(1);
    }

    @Test
    void experimentoEProjetoComExecucaoPromovidaNaoPodemSerRemovidos() {
        Long id = execucaoSimples();
        promocoes.registrar(id, "churn-classifier", TarefaML.CLASSIFICACAO);

        assertThatThrownBy(() -> new ExperimentoRepositorio(banco).remover(baseline.getId()))
                .isInstanceOf(RegistroEmUsoException.class)
                .hasMessage("Não foi possível remover o experimento: ele tem uma execução promovida a versão do catálogo.");
        assertThatThrownBy(() -> new ProjetoRepositorio(banco).remover(churn.getId()))
                .isInstanceOf(RegistroEmUsoException.class)
                .hasMessage("Não foi possível remover o projeto: ele tem uma execução promovida a versão do catálogo.");
        assertThat(execucoes.buscarPorId(id)).isPresent();
    }

    private Long execucaoSimples() {
        return execucaoComArtefato("artefatos/simples.joblib");
    }

    private Long execucaoComArtefato(String artefatoUri) {
        return execucoes.criar(new DadosExecucao(baseline.getId(), "xgboost", "CONCLUIDA", null, null, artefatoUri,
                Map.of(), Map.of(), List.of())).getId();
    }
}
