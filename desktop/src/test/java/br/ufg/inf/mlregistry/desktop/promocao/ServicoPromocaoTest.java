package br.ufg.inf.mlregistry.desktop.promocao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.ufg.inf.mlregistry.comum.TarefaML;
import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.modelo.Experimento;
import br.ufg.inf.mlregistry.desktop.modelo.Projeto;
import br.ufg.inf.mlregistry.desktop.modelo.Promocao;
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

    @Test
    void reenvioPublicaOMesmoEventoEMarcaEnviada() {
        Promocao pendente = promocoes.registrar(execucaoId, "churn-classifier", TarefaML.CLASSIFICACAO);

        ResultadoReenvio resultado = servicoQueEntregaA(1).reenviarPendentes();

        assertThat(publicados).containsExactly(pendente.getEventoJson());
        assertThat(promocoes.situacaoPorExecucao()).containsEntry(execucaoId, StatusPromocao.ENVIADO);
        assertThat(resultado).isEqualTo(new ResultadoReenvio(1, 1, null));
        assertThat(resultado.mensagem()).isEqualTo("1 de 1 promoção pendente reenviada.");
    }

    @Test
    void reenvioPassaPorTodasAsPendentesDaMaisAntigaParaAMaisNova() {
        Promocao primeira = promocoes.registrar(execucaoId, "churn-classifier", TarefaML.CLASSIFICACAO);
        Promocao segunda = promocoes.registrar(outraExecucao(), "churn-classifier", TarefaML.CLASSIFICACAO);

        ResultadoReenvio resultado = servicoQueEntregaA(1).reenviarPendentes();

        assertThat(publicados).containsExactly(primeira.getEventoJson(), segunda.getEventoJson());
        assertThat(promocoes.pendentes()).isEmpty();
        assertThat(resultado.mensagem()).isEqualTo("2 de 2 promoções pendentes reenviadas.");
    }

    @Test
    void semAssinanteOReenvioParaNaPrimeira() {
        promocoes.registrar(execucaoId, "churn-classifier", TarefaML.CLASSIFICACAO);
        promocoes.registrar(outraExecucao(), "churn-classifier", TarefaML.CLASSIFICACAO);

        ResultadoReenvio resultado = servicoQueEntregaA(0).reenviarPendentes();

        assertThat(publicados).hasSize(1);
        assertThat(promocoes.pendentes()).hasSize(2);
        assertThat(resultado).isEqualTo(new ResultadoReenvio(2, 0, Entrega.SEM_ASSINANTE));
        assertThat(resultado.mensagem()).isEqualTo("0 de 2 promoções pendentes reenviadas. "
                + "Nenhum integrador recebeu o evento. As outras continuam pendentes.");
    }

    @Test
    void comORedisForaDoArOReenvioParaEAsPendentesContinuam() {
        promocoes.registrar(execucaoId, "churn-classifier", TarefaML.CLASSIFICACAO);
        promocoes.registrar(outraExecucao(), "churn-classifier", TarefaML.CLASSIFICACAO);
        List<String> tentativas = new ArrayList<>();
        ServicoPromocao servico = new ServicoPromocao(promocoes, json -> {
            tentativas.add(json);
            if (tentativas.size() == 2) {
                throw new PublicacaoFalhouException("Redis fora do ar", new IllegalStateException());
            }
            return 1;
        });

        ResultadoReenvio resultado = servico.reenviarPendentes();

        assertThat(resultado).isEqualTo(new ResultadoReenvio(2, 1, Entrega.REDIS_FORA_DO_AR));
        assertThat(promocoes.pendentes()).hasSize(1);
        assertThat(resultado.mensagem()).isEqualTo("1 de 2 promoções pendentes reenviadas. "
                + "O Redis não respondeu. As outras continuam pendentes.");
    }

    @Test
    void falhaAoRegistrarUmEnvioNaoParaOReenvio() {
        Promocao primeira = promocoes.registrar(execucaoId, "churn-classifier", TarefaML.CLASSIFICACAO);
        promocoes.registrar(outraExecucao(), "churn-classifier", TarefaML.CLASSIFICACAO);
        ServicoPromocao servico = new ServicoPromocao(promocoes, json -> {
            publicados.add(json);
            if (publicados.size() == 1) {
                promocoes.remover(primeira.getId());
            }
            return 1;
        });

        ResultadoReenvio resultado = servico.reenviarPendentes();

        assertThat(publicados).hasSize(2);
        assertThat(resultado).isEqualTo(new ResultadoReenvio(2, 1, null));
        assertThat(resultado.mensagem()).isEqualTo("1 de 2 promoções pendentes reenviadas. "
                + "O envio de alguma delas não foi registrado. As outras continuam pendentes.");
    }

    @Test
    void semPendentesNadaEPublicado() {
        servicoQueEntregaA(1).promover(execucaoId, "churn-classifier", TarefaML.CLASSIFICACAO);
        publicados.clear();

        ResultadoReenvio resultado = servicoQueEntregaA(1).reenviarPendentes();

        assertThat(publicados).isEmpty();
        assertThat(resultado.completo()).isTrue();
        assertThat(resultado.mensagem()).isEqualTo("Nenhuma promoção pendente para reenviar.");
    }

    private Long outraExecucao() {
        Long experimentoId = new ExecucaoRepositorio(banco).dados(execucaoId).orElseThrow().experimentoId();
        return new ExecucaoRepositorio(banco).criar(new DadosExecucao(experimentoId, "lightgbm", "CONCLUIDA", null,
                null, "artefatos/churn-lgbm.joblib", Map.of(), Map.of(), List.of())).getId();
    }

    private ServicoPromocao servicoQueEntregaA(long assinantes) {
        return new ServicoPromocao(promocoes, json -> {
            publicados.add(json);
            return assinantes;
        });
    }
}
