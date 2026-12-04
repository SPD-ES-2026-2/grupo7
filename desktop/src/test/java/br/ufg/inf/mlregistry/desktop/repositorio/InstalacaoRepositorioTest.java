package br.ufg.inf.mlregistry.desktop.repositorio;

import static org.assertj.core.api.Assertions.assertThat;

import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.modelo.Instalacao;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A instalação é criada na primeira abertura do banco e reaproveitada depois.
 */
class InstalacaoRepositorioTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-03T13:00:00Z"), ZoneOffset.UTC);

    @TempDir
    Path pasta;

    @Test
    void primeiraConsultaCriaUmaInstalacaoComUuid() {
        try (BancoSqlite banco = BancoSqlite.abrir(pasta.resolve("teste.db"))) {
            Instalacao instalacao = new InstalacaoRepositorio(banco, RELOGIO).atual();

            assertThat(UUID.fromString(instalacao.getId())).isNotNull();
            assertThat(instalacao.getCriadaEm()).isEqualTo(LocalDateTime.of(2026, 12, 3, 13, 0));
        }
    }

    @Test
    void consultasSeguintesDevolvemAMesmaInstalacaoMesmoDepoisDeReabrir() {
        Path arquivo = pasta.resolve("teste.db");
        String id;
        try (BancoSqlite banco = BancoSqlite.abrir(arquivo)) {
            InstalacaoRepositorio repositorio = new InstalacaoRepositorio(banco, RELOGIO);
            id = repositorio.atual().getId();
            assertThat(repositorio.atual().getId()).isEqualTo(id);
        }

        try (BancoSqlite banco = BancoSqlite.abrir(arquivo)) {
            assertThat(new InstalacaoRepositorio(banco, RELOGIO).atual().getId()).isEqualTo(id);
            assertThat(new Repositorio<>(banco, Instalacao.class).listarTodos()).hasSize(1);
        }
    }
}
