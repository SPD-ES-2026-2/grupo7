package br.ufg.inf.mlregistry.desktop.repositorio;

import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida.DatasetDoEvento;
import br.ufg.inf.mlregistry.comum.EventosJson;
import br.ufg.inf.mlregistry.comum.TarefaML;
import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.modelo.Dataset;
import br.ufg.inf.mlregistry.desktop.modelo.Execucao;
import br.ufg.inf.mlregistry.desktop.modelo.ExecucaoDataset;
import br.ufg.inf.mlregistry.desktop.modelo.Experimento;
import br.ufg.inf.mlregistry.desktop.modelo.Metrica;
import br.ufg.inf.mlregistry.desktop.modelo.Parametro;
import br.ufg.inf.mlregistry.desktop.modelo.Promocao;
import br.ufg.inf.mlregistry.desktop.modelo.StatusPromocao;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Grava as promoções no SQLite. O evento é montado com os dados gravados da execução e guardado
 * como PENDENTE antes de qualquer publicação (caixa de saída transacional, seção 4.2).
 */
public class PromocaoRepositorio extends Repositorio<Promocao, Long> {

    private final String instalacaoId;
    private final Clock relogio;

    /**
     * @param instalacaoId UUID desta instalação do desktop, que vai em todo evento
     */
    public PromocaoRepositorio(BancoSqlite banco, String instalacaoId, Clock relogio) {
        super(banco, Promocao.class, "a promoção");
        this.instalacaoId = Objects.requireNonNull(instalacaoId, "instalacaoId");
        this.relogio = Objects.requireNonNull(relogio, "relogio");
    }

    /**
     * Monta o evento {@code VersaoPromovida} e grava a promoção como PENDENTE, numa transação só.
     *
     * @throws RegistroInexistenteException se a execução não existir mais
     * @throws RegistroRepetidoException    se a execução já tiver sido promovida
     * @throws ExecucaoSemArtefatoException se a execução não tiver URI de artefato
     */
    public Promocao registrar(Long execucaoId, String modeloNome, TarefaML tarefa) {
        try {
            return gravar(em -> {
                Execucao execucao = comExperimentoEProjeto(em, execucaoId);
                if (execucao.getArtefatoUri() == null || execucao.getArtefatoUri().isBlank()) {
                    throw new ExecucaoSemArtefatoException(execucaoId);
                }
                EventoVersaoPromovida evento = EventoVersaoPromovida.novo(
                        dadosDoEvento(em, execucao, modeloNome, tarefa), relogio);
                Promocao promocao = new Promocao(execucao, evento.eventoId(), EventosJson.escrever(evento),
                        LocalDateTime.now(relogio));
                em.persist(promocao);
                return promocao;
            });
        } catch (RegistroRepetidoException e) {
            throw new RegistroRepetidoException("A execução nº " + execucaoId + " já foi promovida.", e);
        }
    }

    /** Registra que algum assinante recebeu o evento da promoção. */
    public void marcarEnviada(Long promocaoId) {
        gravar(em -> {
            Promocao promocao = em.find(Promocao.class, promocaoId);
            if (promocao == null) {
                throw inexistente(null);
            }
            promocao.marcarEnviada();
            return null;
        });
    }

    /** Promoções ainda não recebidas por nenhum assinante, da mais antiga para a mais nova. */
    public List<Promocao> pendentes() {
        return ler(em -> em.createQuery("select p from Promocao p where p.status = :status "
                        + "order by p.criadaEm, p.id", Promocao.class)
                .setParameter("status", StatusPromocao.PENDENTE)
                .getResultList());
    }

    /**
     * Grava na promoção da execução a versão e o estágio que ela ganhou no catálogo.
     *
     * @return se algo mudou; {@code false} também quando a execução não tem promoção nesta instalação
     */
    public boolean registrarNoCatalogo(long execucaoId, String versaoId, String estagio) {
        return gravar(em -> em.createQuery("select p from Promocao p where p.execucao.id = :id", Promocao.class)
                .setParameter("id", execucaoId)
                .getResultStream()
                .findFirst()
                .map(promocao -> promocao.registrarNoCatalogo(versaoId, estagio))
                .orElse(false));
    }

    /**
     * Como {@link #registrarNoCatalogo(long, String, String)}, mas só se o evento da promoção for o
     * informado. Amarra o retorno recebido pelo canal ao evento que esta instalação publicou.
     *
     * @return se algo mudou; {@code false} também quando a execução e o evento não batem
     */
    public boolean registrarRetorno(long execucaoId, String eventoId, String versaoId, String estagio) {
        return gravar(em -> em.createQuery("select p from Promocao p where p.execucao.id = :id "
                        + "and p.eventoId = :eventoId", Promocao.class)
                .setParameter("id", execucaoId)
                .setParameter("eventoId", eventoId)
                .getResultStream()
                .findFirst()
                .map(promocao -> promocao.registrarNoCatalogo(versaoId, estagio))
                .orElse(false));
    }

    /** Estágio no catálogo de cada execução cuja versão já é conhecida, pelo id da execução. */
    public Map<Long, String> estagiosNoCatalogo() {
        return ler(em -> em.createQuery("select p.execucao.id, p.estagioCatalogo from Promocao p "
                        + "where p.estagioCatalogo is not null", Object[].class)
                .getResultStream()
                .collect(Collectors.toUnmodifiableMap(linha -> (Long) linha[0], linha -> (String) linha[1])));
    }

    /** Situação da promoção de cada execução promovida, pelo id da execução. */
    public Map<Long, StatusPromocao> situacaoPorExecucao() {
        return ler(em -> em.createQuery("select p.execucao.id, p.status from Promocao p", Object[].class)
                .getResultStream()
                .collect(Collectors.toUnmodifiableMap(linha -> (Long) linha[0],
                        linha -> (StatusPromocao) linha[1])));
    }

    private static Execucao comExperimentoEProjeto(EntityManager em, Long execucaoId) {
        return em.createQuery("select e from Execucao e join fetch e.experimento x join fetch x.projeto "
                        + "where e.id = :id", Execucao.class)
                .setParameter("id", execucaoId)
                .getResultStream()
                .findFirst()
                .orElseThrow(() -> new RegistroInexistenteException("Não foi possível promover a execução nº "
                        + execucaoId + ": ela não existe mais. Ela pode ter sido removida.", null));
    }

    private EventoVersaoPromovida.Dados dadosDoEvento(EntityManager em, Execucao execucao, String modeloNome,
            TarefaML tarefa) {
        Map<String, String> parametros = ExecucaoRepositorio.daExecucao(em, Parametro.class, execucao).stream()
                .collect(Collectors.toMap(Parametro::getChave, Parametro::getValor));
        Map<String, Double> metricas = ExecucaoRepositorio.daExecucao(em, Metrica.class, execucao).stream()
                .collect(Collectors.toMap(Metrica::getChave, Metrica::getValor));
        List<DatasetDoEvento> datasets = ExecucaoRepositorio.daExecucao(em, ExecucaoDataset.class, execucao).stream()
                .map(uso -> {
                    Dataset dataset = uso.getDataset();
                    return new DatasetDoEvento(dataset.getNome(), dataset.getVersao(), dataset.getCaminho(),
                            dataset.getNumLinhas(), dataset.getHashSha256(), uso.getPapel());
                })
                .toList();
        Experimento experimento = execucao.getExperimento();
        return new EventoVersaoPromovida.Dados(instalacaoId, execucao.getId(), experimento.getProjeto().getNome(),
                experimento.getNome(), modeloNome, tarefa, execucao.getArtefatoUri(), parametros, metricas, datasets);
    }
}
