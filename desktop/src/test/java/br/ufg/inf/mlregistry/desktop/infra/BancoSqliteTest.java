package br.ufg.inf.mlregistry.desktop.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.ufg.inf.mlregistry.desktop.modelo.Experimento;
import br.ufg.inf.mlregistry.desktop.modelo.Projeto;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BancoSqliteTest {

    private static final LocalDateTime CRIACAO = LocalDateTime.of(2026, 12, 2, 18, 30, 15);

    @TempDir
    Path pasta;

    private BancoSqlite banco;

    @BeforeEach
    void abrir() {
        banco = BancoSqlite.abrir(pasta.resolve("teste.db"));
    }

    @AfterEach
    void fechar() {
        banco.close();
    }

    @Test
    void ligaAsChavesEstrangeirasEmCadaConexao() throws SQLException {
        assertThat(consultarInteiro("PRAGMA foreign_keys")).isEqualTo(1);
    }

    @Test
    void esperaOutraConexaoLiberarOBancoEmVezDeFalharNaHora() throws SQLException {
        assertThat(consultarInteiro("PRAGMA busy_timeout")).isEqualTo(5000);
    }

    @Test
    void criaAsChavesEstrangeirasDeclaradasNoEsquema() throws SQLException {
        assertThat(tabelasReferenciadas("experimento")).containsExactly("projeto");
        assertThat(tabelasReferenciadas("execucao_dataset")).containsExactlyInAnyOrder("execucao", "dataset");
        assertThat(tabelasReferenciadas("promocao")).containsExactly("execucao");
    }

    @Test
    void gravaELeUmProjetoPeloHibernate() {
        Long id = banco.emTransacao(em -> {
            Projeto projeto = new Projeto("churn", "Previsão de cancelamento", CRIACAO);
            em.persist(projeto);
            return projeto.getId();
        });

        Projeto lido = banco.emTransacao(em -> em.find(Projeto.class, id));

        assertThat(lido.getNome()).isEqualTo("churn");
        assertThat(lido.getDescricao()).isEqualTo("Previsão de cancelamento");
        assertThat(lido.getCriadoEm()).isEqualTo(CRIACAO);
    }

    @Test
    void guardaADataEmIso8601() throws SQLException {
        banco.emTransacao(em -> {
            em.persist(new Projeto("churn", null, CRIACAO));
            return null;
        });

        assertThat(consultarTexto("SELECT criado_em FROM projeto")).isEqualTo("2026-12-02T18:30:15");
    }

    @Test
    void recusaExperimentoDeProjetoInexistente() {
        assertThatThrownBy(() -> executar("INSERT INTO experimento (projeto_id, nome) VALUES (999, 'baseline')"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("FOREIGN KEY");
    }

    @Test
    void recusaMetricaDeExecucaoInexistente() throws SQLException {
        assertThatThrownBy(() -> executar("INSERT INTO metrica (execucao_id, chave, valor) VALUES (999, 'auc', 0.91)"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("FOREIGN KEY");
        assertThat(consultarInteiro("SELECT count(*) FROM metrica")).isZero();
    }

    @Test
    void apagarUmProjetoApagaSeusExperimentos() throws SQLException {
        Long projetoId = banco.emTransacao(em -> {
            Projeto projeto = new Projeto("churn", null, CRIACAO);
            em.persist(projeto);
            em.persist(new Experimento(projeto, "baseline-xgboost", null));
            return projeto.getId();
        });

        banco.emTransacao(em -> {
            em.remove(em.find(Projeto.class, projetoId));
            return null;
        });

        assertThat(consultarInteiro("SELECT count(*) FROM experimento")).isZero();
    }

    @Test
    void reabrirOBancoMantemOsDados() throws SQLException {
        banco.emTransacao(em -> {
            em.persist(new Projeto("churn", null, CRIACAO));
            return null;
        });
        banco.close();

        banco = BancoSqlite.abrir(pasta.resolve("teste.db"));

        assertThat(consultarInteiro("SELECT count(*) FROM projeto")).isEqualTo(1);
    }

    private List<String> tabelasReferenciadas(String tabela) throws SQLException {
        List<String> tabelas = new ArrayList<>();
        try (Connection conexao = banco.conexao();
                Statement comando = conexao.createStatement();
                ResultSet linhas = comando.executeQuery("PRAGMA foreign_key_list(" + tabela + ")")) {
            while (linhas.next()) {
                tabelas.add(linhas.getString("table"));
            }
        }
        return tabelas;
    }

    private int consultarInteiro(String sql) throws SQLException {
        try (Connection conexao = banco.conexao();
                Statement comando = conexao.createStatement();
                ResultSet linhas = comando.executeQuery(sql)) {
            linhas.next();
            return linhas.getInt(1);
        }
    }

    private String consultarTexto(String sql) throws SQLException {
        try (Connection conexao = banco.conexao();
                Statement comando = conexao.createStatement();
                ResultSet linhas = comando.executeQuery(sql)) {
            linhas.next();
            return linhas.getString(1);
        }
    }

    private void executar(String sql) throws SQLException {
        try (Connection conexao = banco.conexao(); Statement comando = conexao.createStatement()) {
            comando.executeUpdate(sql);
        }
    }
}
