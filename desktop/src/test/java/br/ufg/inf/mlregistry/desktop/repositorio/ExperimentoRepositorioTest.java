package br.ufg.inf.mlregistry.desktop.repositorio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.modelo.Experimento;
import br.ufg.inf.mlregistry.desktop.modelo.Projeto;
import java.nio.file.Path;
import java.time.LocalDateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExperimentoRepositorioTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 3, 10, 0);

    @TempDir
    Path pasta;

    private BancoSqlite banco;
    private ExperimentoRepositorio experimentos;
    private Projeto churn;
    private Projeto fraude;

    @BeforeEach
    void abrir() {
        banco = BancoSqlite.abrir(pasta.resolve("teste.db"));
        ProjetoRepositorio projetos = new ProjetoRepositorio(banco);
        churn = projetos.salvar(new Projeto("churn", null, AGORA));
        fraude = projetos.salvar(new Projeto("fraude", null, AGORA));
        experimentos = new ExperimentoRepositorio(banco);
    }

    @AfterEach
    void fechar() {
        banco.close();
    }

    @Test
    void listaComONomeDoProjetoEmOrdemDeProjetoENome() {
        experimentos.salvar(new Experimento(fraude, "baseline", null));
        experimentos.salvar(new Experimento(churn, "xgboost", null));
        experimentos.salvar(new Experimento(churn, "baseline", null));

        assertThat(experimentos.listarComProjeto())
                .extracting(e -> e.getProjeto().getNome() + "/" + e.getNome())
                .containsExactly("churn/baseline", "churn/xgboost", "fraude/baseline");
    }

    @Test
    void nomeRepetidoNoMesmoProjetoExplicaOConflito() {
        experimentos.salvar(new Experimento(churn, "baseline", null));

        assertThatThrownBy(() -> experimentos.salvar(new Experimento(churn, "baseline", "outro")))
                .isInstanceOf(RegistroRepetidoException.class)
                .hasMessage("Já existe um experimento chamado \"baseline\" neste projeto.");
    }

    @Test
    void mesmoNomeEmOutroProjetoEPermitido() {
        experimentos.salvar(new Experimento(churn, "baseline", null));
        experimentos.salvar(new Experimento(fraude, "baseline", null));

        assertThat(experimentos.listarTodos()).hasSize(2);
    }

    @Test
    void alteraNomeDescricaoEProjeto() {
        Long id = experimentos.salvar(new Experimento(churn, "baseline", null)).getId();
        Experimento lido = experimentos.buscarPorId(id).orElseThrow();

        lido.alterar(fraude, "random-forest", "100 árvores");
        experimentos.salvar(lido);

        Experimento relido = experimentos.listarComProjeto().getFirst();
        assertThat(relido.getId()).isEqualTo(id);
        assertThat(relido.getNome()).isEqualTo("random-forest");
        assertThat(relido.getDescricao()).isEqualTo("100 árvores");
        assertThat(relido.getProjeto().getNome()).isEqualTo("fraude");
    }
}
