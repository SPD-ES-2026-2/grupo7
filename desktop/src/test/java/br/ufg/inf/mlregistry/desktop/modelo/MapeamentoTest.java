package br.ufg.inf.mlregistry.desktop.modelo;

import static org.assertj.core.api.Assertions.assertThat;

import br.ufg.inf.mlregistry.comum.PapelDataset;
import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import java.nio.file.Path;
import java.time.LocalDateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Cada entidade é gravada e lida de volta, conferindo o mapeamento dos tipos no SQLite.
 */
class MapeamentoTest {

    private static final LocalDateTime INICIO = LocalDateTime.of(2026, 12, 3, 9, 15, 30);
    private static final String HASH = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08";

    @TempDir
    Path pasta;

    private BancoSqlite banco;
    private Execucao execucao;

    @BeforeEach
    void abrir() {
        banco = BancoSqlite.abrir(pasta.resolve("teste.db"));
        execucao = gravar(new Execucao(
                gravar(new Experimento(gravar(new Projeto("churn", null, INICIO)), "baseline", null)),
                "xgboost", "CONCLUIDA", INICIO, INICIO.plusMinutes(12), "artefatos/churn.joblib"));
    }

    @AfterEach
    void fechar() {
        banco.close();
    }

    @Test
    void execucaoGuardaDatasStatusEArtefato() {
        Execucao lida = ler(Execucao.class, execucao.getId());

        assertThat(lida.getAlgoritmo()).isEqualTo("xgboost");
        assertThat(lida.getStatus()).isEqualTo("CONCLUIDA");
        assertThat(lida.getInicio()).isEqualTo(INICIO);
        assertThat(lida.getFim()).isEqualTo(INICIO.plusMinutes(12));
        assertThat(lida.getArtefatoUri()).isEqualTo("artefatos/churn.joblib");
    }

    @Test
    void metricaGuardaValorReal() {
        Long id = gravar(new Metrica(execucao, "auc", 0.9134)).getId();

        assertThat(ler(Metrica.class, id).getValor()).isEqualTo(0.9134);
    }

    @Test
    void parametroGuardaChaveEValor() {
        Long id = gravar(new Parametro(execucao, "learning_rate", "0.1")).getId();

        Parametro lido = ler(Parametro.class, id);
        assertThat(lido.getChave()).isEqualTo("learning_rate");
        assertThat(lido.getValor()).isEqualTo("0.1");
    }

    @Test
    void datasetGuardaNumeroDeLinhasGrandeOuAusente() {
        Long grande = gravar(new Dataset("eventos", "1.0", "data/eventos.parquet", 5_000_000_000L, HASH)).getId();
        Long semLinhas = gravar(new Dataset("clientes", "1.0", "data/clientes.parquet", null,
                HASH.replace('9', '8'))).getId();

        assertThat(ler(Dataset.class, grande).getNumLinhas()).isEqualTo(5_000_000_000L);
        assertThat(ler(Dataset.class, semLinhas).getNumLinhas()).isNull();
    }

    @Test
    void vinculoGuardaOPapelDoDataset() {
        Dataset dataset = gravar(new Dataset("clientes", "2.1", "data/clientes.parquet", 10L, HASH));
        Long id = gravar(new ExecucaoDataset(execucao, dataset, PapelDataset.VALIDACAO)).getId();

        assertThat(ler(ExecucaoDataset.class, id).getPapel()).isEqualTo(PapelDataset.VALIDACAO);
    }

    @Test
    void promocaoComecaPendenteESemRetornoDoCatalogo() {
        Long id = gravar(new Promocao(execucao, "evento-1", "{\"tipo\":\"VersaoPromovida\"}", INICIO)).getId();

        Promocao lida = ler(Promocao.class, id);
        assertThat(lida.getStatus()).isEqualTo(StatusPromocao.PENDENTE);
        assertThat(lida.getEventoId()).isEqualTo("evento-1");
        assertThat(lida.getEventoJson()).contains("VersaoPromovida");
        assertThat(lida.getCriadaEm()).isEqualTo(INICIO);
        assertThat(lida.getVersaoIdCatalogo()).isNull();
        assertThat(lida.getEstagioCatalogo()).isNull();
    }

    private <T> T gravar(T entidade) {
        return banco.emTransacao(em -> {
            em.persist(entidade);
            return entidade;
        });
    }

    private <T> T ler(Class<T> tipo, Long id) {
        return banco.emTransacao(em -> em.find(tipo, id));
    }
}
