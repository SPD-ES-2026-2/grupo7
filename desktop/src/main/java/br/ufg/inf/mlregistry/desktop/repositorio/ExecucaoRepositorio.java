package br.ufg.inf.mlregistry.desktop.repositorio;

import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.modelo.Dataset;
import br.ufg.inf.mlregistry.desktop.modelo.Execucao;
import br.ufg.inf.mlregistry.desktop.modelo.ExecucaoDataset;
import br.ufg.inf.mlregistry.desktop.modelo.Experimento;
import br.ufg.inf.mlregistry.desktop.modelo.Metrica;
import br.ufg.inf.mlregistry.desktop.modelo.Parametro;
import jakarta.persistence.EntityManager;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Acesso às execuções no SQLite. A execução é gravada junto com os parâmetros, as métricas e os
 * datasets numa transação só: se um deles falhar, nada é gravado.
 */
public class ExecucaoRepositorio extends Repositorio<Execucao, Long> {

    public ExecucaoRepositorio(BancoSqlite banco) {
        super(banco, Execucao.class, "a execução");
    }

    /**
     * @throws ReferenciaInexistenteException se o experimento ou algum dataset não existir mais
     */
    public Execucao criar(DadosExecucao dados) {
        return gravar(em -> {
            Execucao execucao = new Execucao(em.getReference(Experimento.class, dados.experimentoId()),
                    dados.algoritmo(), dados.status(), dados.inicio(), dados.fim(), dados.artefatoUri());
            em.persist(execucao);
            inserirDetalhes(em, execucao, dados);
            return execucao;
        });
    }

    /**
     * Grava os novos campos e troca os parâmetros, as métricas e os datasets pelos informados.
     *
     * @throws RegistroInexistenteException   se a execução tiver sido removida
     * @throws ReferenciaInexistenteException se o experimento ou algum dataset não existir mais
     */
    public Execucao alterar(Long id, DadosExecucao dados) {
        return gravar(em -> {
            Execucao execucao = em.find(Execucao.class, id);
            if (execucao == null) {
                throw inexistente(null);
            }
            execucao.alterar(em.getReference(Experimento.class, dados.experimentoId()), dados.algoritmo(),
                    dados.status(), dados.inicio(), dados.fim(), dados.artefatoUri());
            for (String entidade : List.of("Parametro", "Metrica", "ExecucaoDataset")) {
                em.createQuery("delete from " + entidade + " d where d.execucao = :execucao")
                        .setParameter("execucao", execucao)
                        .executeUpdate();
            }
            inserirDetalhes(em, execucao, dados);
            return execucao;
        });
    }

    /**
     * @throws RegistroEmUsoException se a execução tiver sido promovida
     */
    @Override
    public boolean remover(Long id) {
        try {
            return super.remover(id);
        } catch (RegistroEmUsoException e) {
            throw new RegistroEmUsoException(
                    "A execução nº " + id + " foi promovida a versão do catálogo e não pode ser removida.", e);
        }
    }

    /** Lê a execução com os detalhes, na ordem em que foram gravados. */
    public Optional<DadosExecucao> dados(Long id) {
        return ler(em -> {
            Execucao execucao = em.find(Execucao.class, id);
            if (execucao == null) {
                return Optional.empty();
            }
            Map<String, String> parametros = new LinkedHashMap<>();
            daExecucao(em, Parametro.class, execucao).forEach(p -> parametros.put(p.getChave(), p.getValor()));
            Map<String, Double> metricas = new LinkedHashMap<>();
            daExecucao(em, Metrica.class, execucao).forEach(m -> metricas.put(m.getChave(), m.getValor()));
            List<UsoDeDataset> datasets = daExecucao(em, ExecucaoDataset.class, execucao).stream()
                    .map(v -> new UsoDeDataset(v.getDataset().getId(), v.getPapel()))
                    .toList();
            return Optional.of(new DadosExecucao(execucao.getExperimento().getId(), execucao.getAlgoritmo(),
                    execucao.getStatus(), execucao.getInicio(), execucao.getFim(), execucao.getArtefatoUri(),
                    parametros, metricas, datasets));
        });
    }

    /** Lista as execuções já com o experimento e o projeto carregados, das mais novas para as mais antigas. */
    public List<Execucao> listarComExperimento() {
        return ler(em -> em.createQuery("select e from Execucao e join fetch e.experimento x "
                        + "join fetch x.projeto order by e.id desc", Execucao.class)
                .getResultList());
    }

    private static void inserirDetalhes(EntityManager em, Execucao execucao, DadosExecucao dados) {
        dados.parametros().forEach((chave, valor) -> em.persist(new Parametro(execucao, chave, valor)));
        dados.metricas().forEach((chave, valor) -> em.persist(new Metrica(execucao, chave, valor)));
        for (UsoDeDataset uso : dados.datasets()) {
            em.persist(new ExecucaoDataset(execucao, em.getReference(Dataset.class, uso.datasetId()), uso.papel()));
        }
    }

    static <D> List<D> daExecucao(EntityManager em, Class<D> tipo, Execucao execucao) {
        return em.createQuery("select d from " + tipo.getSimpleName() + " d where d.execucao = :execucao order by d.id",
                        tipo)
                .setParameter("execucao", execucao)
                .getResultList();
    }
}
