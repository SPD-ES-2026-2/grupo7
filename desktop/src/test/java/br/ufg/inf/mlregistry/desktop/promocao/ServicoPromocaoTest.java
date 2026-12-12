package br.ufg.inf.mlregistry.desktop.promocao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.ufg.inf.mlregistry.comum.TarefaML;
import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.modelo.Experimento;
import br.ufg.inf.mlregistry.desktop.modelo.Projeto;
import br.ufg.inf.mlregistry.desktop.modelo.StatusPromocao;
import br.ufg.inf.mlregistry.desktop.promocao.ResultadoPromocao.Entrega;
import br.ufg.inf.mlregistry.desktop.repositorio.DadosExecucao;
import br.ufg.inf.mlregistry.desktop.repositorio.ExecucaoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.ExperimentoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.InstalacaoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.ProjetoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.PromocaoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.RegistroRepetidoException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A promoção é gravada antes de publicar e só vira ENVIADO quando algum assinante recebeu o evento.
 */
class ServicoPromocaoTest {

    @TempDir
    Path pasta;

    private final List<String> publicados = new ArrayList<>();
    private BancoSqlite banco;
    private PromocaoRepositorio promocoes;
    private Long execucaoId;

    @BeforeEach
    void abrir() {
        banco = BancoSqlite.abrir(pasta.resolve("teste.db"));
        Clock relogio = Clock.systemUTC();
        String instalacaoId = new InstalacaoRepositorio(banco, relogio).atual().getId();
        Projeto churn = new ProjetoRepositorio(banco).salvar(new Projeto("churn", null, LocalDateTime.now()));
        Experimento baseline = new ExperimentoRepositorio(banco).salvar(new Experimento(churn, "baseline", null));
        execucaoId = new ExecucaoRepositorio(banco).criar(new DadosExecucao(baseline.getId(), "xgboost",
                "CONCLUIDA", null, null, "artefatos/churn.joblib", Map.of(), Map.of("auc", 0.91), List.of())).getId();
        promocoes = new PromocaoRepositorio(banco, instalacaoId, relogio);
    }

    @AfterEach
    void fechar() {
        banco.close();
    }

    @Test
    void comAssinanteAPromocaoViraEnviada() {
        ServicoPromocao servico = servicoQueEntregaA(1);

        ResultadoPromocao resultado = servico.promover(execucaoId, "churn-classifier", TarefaML.CLASSIFICACAO);

        assertThat(resultado.entrega()).isEqualTo(Entrega.ENTREGUE);
        assertThat(servico.situacaoPorExecucao()).containsEntry(execucaoId, StatusPromocao.ENVIADO);
        assertThat(publicados).containsExactly(promocoes.listarTodos().getFirst().getEventoJson());
        assertThat(resultado.mensagem())
                .isEqualTo("Execução nº " + execucaoId + " promovida. O evento chegou a 1 assinante.");
    }

    @Test
    void mensagemContaOsAssinantesNoPlural() {
        ResultadoPromocao resultado = servicoQueEntregaA(2).promover(execucaoId, "churn-classifier",
                TarefaML.CLASSIFICACAO);

        assertThat(resultado.mensagem()).endsWith("O evento chegou a 2 assinantes.");
    }

    @Test
    void semAssinanteAPromocaoFicaPendente() {
        ResultadoPromocao resultado = servicoQueEntregaA(0).promover(execucaoId, "churn-classifier",
                TarefaML.CLASSIFICACAO);

        assertThat(resultado.entrega()).isEqualTo(Entrega.SEM_ASSINANTE);
        assertThat(promocoes.situacaoPorExecucao()).containsEntry(execucaoId, StatusPromocao.PENDENTE);
        assertThat(resultado.mensagem()).isEqualTo("Execução nº " + execucaoId
                + " promovida, mas nenhum integrador recebeu o evento. A promoção ficou pendente.");
    }

    @Test
    void comORedisForaDoArAPromocaoContinuaGravadaComoPendente() {
        ServicoPromocao servico = new ServicoPromocao(promocoes, json -> {
            throw new PublicacaoFalhouException("Redis fora do ar", new IllegalStateException());
        });

        ResultadoPromocao resultado = servico.promover(execucaoId, "churn-classifier", TarefaML.CLASSIFICACAO);

        assertThat(resultado.entrega()).isEqualTo(Entrega.REDIS_FORA_DO_AR);
        assertThat(promocoes.situacaoPorExecucao()).containsEntry(execucaoId, StatusPromocao.PENDENTE);
        assertThat(resultado.mensagem()).isEqualTo("Execução nº " + execucaoId
                + " promovida, mas o Redis não respondeu. A promoção ficou pendente.");
    }

    @Test
    void falhaAoRegistrarOEnvioNaoViraFalhaDaPromocao() {
        ServicoPromocao servico = new ServicoPromocao(promocoes, json -> {
            // Simula a falha ao marcar ENVIADO: a linha some entre a entrega e a atualização.
            promocoes.remover(promocoes.listarTodos().getFirst().getId());
            return 1;
        });

        ResultadoPromocao resultado = servico.promover(execucaoId, "churn-classifier", TarefaML.CLASSIFICACAO);

        assertThat(resultado.entrega()).isEqualTo(Entrega.ENTREGUE_SEM_REGISTRO);
        assertThat(resultado.mensagem()).isEqualTo("Execução nº " + execucaoId + " promovida e o evento chegou a "
                + "1 assinante, mas não foi possível registrar o envio. A promoção ficou pendente.");
    }

    @Test
    void promocaoRecusadaNaoPublicaNada() {
        ServicoPromocao servico = servicoQueEntregaA(1);
        servico.promover(execucaoId, "churn-classifier", TarefaML.CLASSIFICACAO);

        assertThatThrownBy(() -> servico.promover(execucaoId, "churn-classifier", TarefaML.CLASSIFICACAO))
                .isInstanceOf(RegistroRepetidoException.class);
        assertThat(publicados).hasSize(1);
    }

    private ServicoPromocao servicoQueEntregaA(long assinantes) {
        return new ServicoPromocao(promocoes, json -> {
            publicados.add(json);
            return assinantes;
        });
    }
}
