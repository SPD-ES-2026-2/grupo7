package br.ufg.inf.mlregistry.desktop.promocao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.ufg.inf.mlregistry.comum.Estagio;
import br.ufg.inf.mlregistry.comum.EventoVersaoRegistrada;
import br.ufg.inf.mlregistry.comum.TarefaML;
import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.modelo.Experimento;
import br.ufg.inf.mlregistry.desktop.modelo.Projeto;
import br.ufg.inf.mlregistry.desktop.modelo.StatusPromocao;
import br.ufg.inf.mlregistry.desktop.repositorio.DadosExecucao;
import br.ufg.inf.mlregistry.desktop.repositorio.ExecucaoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.ExperimentoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.InstalacaoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.ProjetoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.PromocaoRepositorio;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Retorno do integrador aplicado nas promoções, pelo canal e pela sincronização com a API.
 */
class ServicoRetornoTest {

    private static final Instant AGORA = Instant.parse("2026-12-11T22:00:00Z");

    @TempDir
    Path pasta;

    private final List<VersaoNoCatalogo> noCatalogo = new ArrayList<>();
    private BancoSqlite banco;
    private String instalacaoId;
    private PromocaoRepositorio promocoes;
    private ServicoRetorno servico;
    private Long promovida;
    private String eventoId;

    @BeforeEach
    void abrir() {
        banco = BancoSqlite.abrir(pasta.resolve("teste.db"));
        Clock relogio = Clock.systemUTC();
        instalacaoId = new InstalacaoRepositorio(banco, relogio).atual().getId();
        Projeto churn = new ProjetoRepositorio(banco).salvar(new Projeto("churn", null, LocalDateTime.now()));
        Experimento baseline = new ExperimentoRepositorio(banco).salvar(new Experimento(churn, "baseline", null));
        ExecucaoRepositorio execucoes = new ExecucaoRepositorio(banco);
        promovida = execucoes.criar(new DadosExecucao(baseline.getId(), "xgboost", "CONCLUIDA", null, null,
                "artefatos/churn.joblib", Map.of(), Map.of(), List.of())).getId();
        promocoes = new PromocaoRepositorio(banco, instalacaoId, relogio);
        eventoId = promocoes.registrar(promovida, "churn-classifier", TarefaML.CLASSIFICACAO).getEventoId();
        servico = new ServicoRetorno(promocoes, instalacaoId, instalacao -> {
            assertThat(instalacao).isEqualTo(instalacaoId);
            return List.copyOf(noCatalogo);
        });
    }

    @AfterEach
    void fechar() {
        banco.close();
    }

    @Test
    void retornoDestaInstalacaoGravaVersaoEEstagio() {
        assertThat(servico.aplicar(retorno(instalacaoId, promovida, Estagio.NENHUM))).isTrue();

        assertThat(promocoes.situacaoPorExecucao()).containsEntry(promovida, StatusPromocao.ENVIADO);
        assertThat(promocoes.estagiosNoCatalogo()).containsEntry(promovida, "NENHUM");
        assertThat(promocoes.listarTodos().getFirst().getVersaoIdCatalogo()).isEqualTo("v1");
    }

    @Test
    void retornoRepetidoNaoMudaNada() {
        servico.aplicar(retorno(instalacaoId, promovida, Estagio.NENHUM));

        assertThat(servico.aplicar(retorno(instalacaoId, promovida, Estagio.NENHUM))).isFalse();
    }

    @Test
    void retornoDeOutraInstalacaoEIgnorado() {
        assertThat(servico.aplicar(retorno("outra-instalacao", promovida, Estagio.NENHUM))).isFalse();

        assertThat(promocoes.situacaoPorExecucao()).containsEntry(promovida, StatusPromocao.PENDENTE);
        assertThat(promocoes.estagiosNoCatalogo()).isEmpty();
    }

    @Test
    void retornoComOutroEventoDaMesmaExecucaoEIgnorado() {
        EventoVersaoRegistrada outroEvento = new EventoVersaoRegistrada(EventoVersaoRegistrada.TIPO, 1, AGORA,
                "evento-que-esta-instalacao-nao-publicou", instalacaoId, promovida, "m1", "churn-classifier", "v9", 1,
                Estagio.PRODUCTION);
        EventoVersaoRegistrada semEvento = new EventoVersaoRegistrada(EventoVersaoRegistrada.TIPO, 1, AGORA, null,
                instalacaoId, promovida, "m1", "churn-classifier", "v9", 1, Estagio.PRODUCTION);

        assertThat(servico.aplicar(outroEvento)).isFalse();
        assertThat(servico.aplicar(semEvento)).isFalse();
        assertThat(promocoes.situacaoPorExecucao()).containsEntry(promovida, StatusPromocao.PENDENTE);
        assertThat(promocoes.estagiosNoCatalogo()).isEmpty();
    }

    @Test
    void retornoDeTipoOuEsquemaDesconhecidoEIgnorado() {
        EventoVersaoRegistrada outroTipo = new EventoVersaoRegistrada("OutraCoisa", 1, AGORA, "e1", instalacaoId,
                promovida, "m1", "churn-classifier", "v1", 1, Estagio.NENHUM);
        EventoVersaoRegistrada esquemaNovo = new EventoVersaoRegistrada(EventoVersaoRegistrada.TIPO, 2, AGORA, "e1",
                instalacaoId, promovida, "m1", "churn-classifier", "v1", 1, Estagio.NENHUM);

        assertThat(servico.aplicar(outroTipo)).isFalse();
        assertThat(servico.aplicar(esquemaNovo)).isFalse();
        assertThat(promocoes.estagiosNoCatalogo()).isEmpty();
    }

    @Test
    void sincronizacaoPegaOQueSePerdeuEOEstagioMudadoNoCatalogo() {
        noCatalogo.add(new VersaoNoCatalogo("v1", promovida, 1, Estagio.NENHUM));
        assertThat(servico.sincronizar()).isEqualTo(1);

        noCatalogo.set(0, new VersaoNoCatalogo("v1", promovida, 1, Estagio.STAGING));
        assertThat(servico.sincronizar()).isEqualTo(1);
        assertThat(servico.sincronizar()).isZero();

        assertThat(promocoes.estagiosNoCatalogo()).containsEntry(promovida, "STAGING");
        assertThat(promocoes.situacaoPorExecucao()).containsEntry(promovida, StatusPromocao.ENVIADO);
    }

    @Test
    void sincronizacaoIgnoraVersaoDeExecucaoSemPromocao() {
        noCatalogo.add(new VersaoNoCatalogo("v9", 999L, 1, Estagio.NENHUM));

        assertThat(servico.sincronizar()).isZero();
    }

    @Test
    void apiForaDoArNaSincronizacaoChegaComoCatalogoIndisponivel() {
        ServicoRetorno semApi = new ServicoRetorno(promocoes, instalacaoId, instalacao -> {
            throw new CatalogoIndisponivelException("A API em http://localhost:1 não respondeu", null);
        });

        assertThatThrownBy(semApi::sincronizar).isInstanceOf(CatalogoIndisponivelException.class)
                .hasMessage("A API em http://localhost:1 não respondeu");
        assertThat(promocoes.situacaoPorExecucao()).containsEntry(promovida, StatusPromocao.PENDENTE);
    }

    private EventoVersaoRegistrada retorno(String instalacao, long execucaoId, Estagio estagio) {
        return new EventoVersaoRegistrada(EventoVersaoRegistrada.TIPO, 1, AGORA, eventoId, instalacao, execucaoId,
                "m1", "churn-classifier", "v1", 1, estagio);
    }
}
