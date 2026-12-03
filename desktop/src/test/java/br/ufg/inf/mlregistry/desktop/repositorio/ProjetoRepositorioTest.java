package br.ufg.inf.mlregistry.desktop.repositorio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.modelo.Projeto;
import java.nio.file.Path;
import java.time.LocalDateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProjetoRepositorioTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 2, 19, 0);

    @TempDir
    Path pasta;

    private BancoSqlite banco;
    private ProjetoRepositorio repositorio;

    @BeforeEach
    void abrir() {
        banco = BancoSqlite.abrir(pasta.resolve("teste.db"));
        repositorio = new ProjetoRepositorio(banco);
    }

    @AfterEach
    void fechar() {
        banco.close();
    }

    @Test
    void salvaEListaEmOrdemDeNome() {
        repositorio.salvar(new Projeto("segmentacao", null, AGORA));
        repositorio.salvar(new Projeto("churn", null, AGORA));

        assertThat(repositorio.listarTodos()).extracting(Projeto::getNome).containsExactly("churn", "segmentacao");
    }

    @Test
    void salvarDevolveOProjetoComId() {
        Projeto salvo = repositorio.salvar(new Projeto("churn", null, AGORA));

        assertThat(salvo.getId()).isNotNull();
    }

    @Test
    void recusaNomeRepetido() {
        repositorio.salvar(new Projeto("churn", null, AGORA));

        assertThatThrownBy(() -> repositorio.salvar(new Projeto("churn", "outro", AGORA)))
                .isInstanceOf(NomeRepetidoException.class)
                .hasMessageContaining("churn");
    }
}
