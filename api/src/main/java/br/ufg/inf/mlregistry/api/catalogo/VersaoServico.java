package br.ufg.inf.mlregistry.api.catalogo;

import br.ufg.inf.mlregistry.api.erro.ConflitoException;
import br.ufg.inf.mlregistry.api.erro.RecursoNaoEncontradoException;
import br.ufg.inf.mlregistry.api.erro.TransicaoInvalidaException;
import br.ufg.inf.mlregistry.comum.Estagio;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Casos de uso das versões de modelo.
 */
@Service
public class VersaoServico {

    private final VersaoRepositorio versoes;
    private final ModeloRepositorio modelos;
    private final DatasetRepositorio datasets;
    private final NumeracaoDeVersoes numeracao;
    private final Clock relogio;

    public VersaoServico(VersaoRepositorio versoes, ModeloRepositorio modelos, DatasetRepositorio datasets,
            NumeracaoDeVersoes numeracao, Clock relogio) {
        this.versoes = versoes;
        this.modelos = modelos;
        this.datasets = datasets;
        this.numeracao = numeracao;
        this.relogio = relogio;
    }

    /** Lista as versões do modelo em ordem de número; {@code estagio} nulo traz todas. */
    public List<Versao> listar(String modeloId, Estagio estagio) {
        exigirModelo(modeloId);
        return estagio == null
                ? versoes.findByModeloIdOrderByNumeroAsc(modeloId)
                : versoes.findByModeloIdAndEstagioOrderByNumeroAsc(modeloId, estagio);
    }

    /**
     * Versões que vieram das execuções de uma instalação do desktop, em ordem de execução. Com
     * {@code execucaoId}, traz no máximo uma, porque a origem é única no catálogo.
     */
    public List<Versao> porOrigem(String instalacaoId, Long execucaoId) {
        return execucaoId == null
                ? versoes.findByOrigemInstalacaoIdOrderByOrigemExecucaoIdAsc(instalacaoId)
                : versoes.findByOrigemInstalacaoIdAndOrigemExecucaoId(instalacaoId, execucaoId);
    }

    public Versao buscar(String id) {
        return versoes.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Versão " + id + " não encontrada."));
    }

    /**
     * Cria a versão em NENHUM. Origem repetida e dataset não cadastrado são verificados antes de
     * incrementar a numeração, para não gastar um número (seção 4.3).
     */
    public Versao criar(String modeloId, VersaoRequisicao dados) {
        exigirModelo(modeloId);
        Origem origem = dados.origem() == null ? null : dados.origem().paraOrigem();
        if (origem != null
                && versoes.existsByOrigemInstalacaoIdAndOrigemExecucaoId(origem.instalacaoId(), origem.execucaoId())) {
            throw new ConflitoException("A execução " + origem.execucaoId() + " da instalação "
                    + origem.instalacaoId() + " já foi registrada como versão.");
        }
        List<DatasetRef> refs = dados.datasets() == null
                ? List.of()
                : dados.datasets().stream().map(this::resolver).toList();
        int numero = numeracao.proximoNumero(modeloId).orElseThrow(() -> ModeloServico.naoEncontrado(modeloId));
        return versoes.save(Versao.nova(modeloId, numero, dados.artefatoUri(), dados.metricasResumo(),
                dados.parametros(), refs, origem, relogio.instant()));
    }

    /** Muda o estágio seguindo a regra de {@link Estagio#podeIrPara(Estagio)}. */
    public Versao mudarEstagio(String id, Estagio destino) {
        Versao atual = buscar(id);
        if (!atual.estagio().podeIrPara(destino)) {
            throw new TransicaoInvalidaException(atual.estagio(), destino);
        }
        return versoes.save(atual.withEstagio(destino));
    }

    private void exigirModelo(String modeloId) {
        if (!modelos.existsById(modeloId)) {
            throw ModeloServico.naoEncontrado(modeloId);
        }
    }

    private DatasetRef resolver(DatasetUsado usado) {
        Dataset dataset = datasets.findByHashSha256(usado.hashSha256())
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Dataset com hash " + usado.hashSha256() + " não está cadastrado."));
        return new DatasetRef(dataset.id(), dataset.nome(), dataset.versao(), dataset.hashSha256(), usado.papel());
    }
}
