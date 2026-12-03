package br.ufg.inf.mlregistry.desktop.infra;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.Persistence;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Banco SQLite local do desktop: aplica o {@code schema.sql}, liga as chaves estrangeiras e a
 * espera por bloqueio em cada conexão e entrega um {@link EntityManager} do Hibernate para o trabalho.
 */
public final class BancoSqlite implements AutoCloseable {

    private static final String UNIDADE_DE_PERSISTENCIA = "mlregistry";
    private static final String ESQUEMA = "/db/schema.sql";
    /** Quanto uma conexão espera outra liberar o arquivo antes de desistir com SQLITE_BUSY. */
    private static final int ESPERA_POR_BLOQUEIO_MS = 5000;

    private final String url;
    private final EntityManagerFactory fabrica;

    private BancoSqlite(String url, EntityManagerFactory fabrica) {
        this.url = url;
        this.fabrica = fabrica;
    }

    /**
     * Abre (ou cria) o banco no arquivo informado.
     *
     * @throws IllegalStateException se o esquema não puder ser aplicado
     */
    public static BancoSqlite abrir(Path arquivo) {
        Path absoluto = arquivo.toAbsolutePath();
        criarPasta(absoluto.getParent());
        String url = "jdbc:sqlite:" + absoluto + "?foreign_keys=on&busy_timeout=" + ESPERA_POR_BLOQUEIO_MS;
        aplicarEsquema(url);
        EntityManagerFactory fabrica = Persistence.createEntityManagerFactory(
                UNIDADE_DE_PERSISTENCIA, Map.of("jakarta.persistence.jdbc.url", url));
        return new BancoSqlite(url, fabrica);
    }

    /**
     * Executa o trabalho numa transação: confirma se ele termina, desfaz se ele lança exceção.
     */
    public <T> T emTransacao(Function<EntityManager, T> trabalho) {
        EntityManager em = fabrica.createEntityManager();
        EntityTransaction transacao = em.getTransaction();
        try {
            transacao.begin();
            T resultado = trabalho.apply(em);
            transacao.commit();
            return resultado;
        } catch (RuntimeException e) {
            if (transacao.isActive()) {
                transacao.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    /**
     * Abre uma conexão JDBC direta, já com as chaves estrangeiras ligadas.
     */
    public Connection conexao() throws SQLException {
        return DriverManager.getConnection(url);
    }

    @Override
    public void close() {
        fabrica.close();
    }

    private static void criarPasta(Path pasta) {
        try {
            Files.createDirectories(pasta);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível criar a pasta do banco: " + pasta, e);
        }
    }

    private static void aplicarEsquema(String url) {
        List<String> comandos = lerComandos();
        try (Connection conexao = DriverManager.getConnection(url)) {
            conexao.setAutoCommit(false);
            try (Statement statement = conexao.createStatement()) {
                for (String comando : comandos) {
                    statement.executeUpdate(comando);
                }
                conexao.commit();
            } catch (SQLException e) {
                conexao.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Não foi possível aplicar o esquema do banco em " + url, e);
        }
    }

    private static List<String> lerComandos() {
        try (InputStream entrada = BancoSqlite.class.getResourceAsStream(ESQUEMA)) {
            if (entrada == null) {
                throw new IllegalStateException("Esquema não encontrado no classpath: " + ESQUEMA);
            }
            String semComentarios = new String(entrada.readAllBytes(), StandardCharsets.UTF_8)
                    .lines()
                    .filter(linha -> !linha.strip().startsWith("--"))
                    .collect(Collectors.joining("\n"));
            return Arrays.stream(semComentarios.split(";"))
                    .map(String::strip)
                    .filter(comando -> !comando.isEmpty())
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível ler o esquema " + ESQUEMA, e);
        }
    }
}
