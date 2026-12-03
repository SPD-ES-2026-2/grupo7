package br.ufg.inf.mlregistry.desktop.repositorio;

import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import jakarta.persistence.EntityManager;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PersistenceException;
import java.util.List;
import java.util.Optional;

/**
 * Operações comuns a todas as entidades do desktop, cada uma na sua própria transação. As
 * violações de restrição do SQLite viram {@link RegistroRepetidoException},
 * {@link ReferenciaInexistenteException} ou {@link RegistroEmUsoException}.
 *
 * <p>As associações {@code @ManyToOne} são preguiçosas: fora do repositório, use só o id da
 * entidade associada, ou faça uma consulta com {@code join fetch}.
 *
 * @param <T>  tipo da entidade
 * @param <ID> tipo do id
 */
public class Repositorio<T, ID> {

    private final BancoSqlite banco;
    private final Class<T> tipo;

    public Repositorio(BancoSqlite banco, Class<T> tipo) {
        this.banco = banco;
        this.tipo = tipo;
    }

    /**
     * Insere a entidade se ela ainda não tem id; senão, grava as alterações. A decisão pelo id
     * serve às entidades com id gerado pelo banco. {@code Instalacao}, que tem id atribuído, é
     * criada só por {@link InstalacaoRepositorio}.
     *
     * @return a entidade gravada, com o id preenchido
     * @throws RegistroInexistenteException se a entidade alterada já tiver sido removida
     */
    public T salvar(T entidade) {
        try {
            return banco.emTransacao(em -> {
                if (idDe(em, entidade) == null) {
                    em.persist(entidade);
                    return entidade;
                }
                return em.merge(entidade);
            });
        } catch (OptimisticLockException e) {
            throw new RegistroInexistenteException(
                    "Este " + nomeDoTipo() + " não existe mais. Ele pode ter sido removido.", e);
        } catch (PersistenceException e) {
            if (ViolacaoDeRestricao.unicidade(e)) {
                throw new RegistroRepetidoException(
                        "Já existe " + nomeDoTipo() + " com esses dados, que precisam ser únicos.", e);
            }
            if (ViolacaoDeRestricao.chaveEstrangeira(e)) {
                throw new ReferenciaInexistenteException(
                        "O registro ligado a este " + nomeDoTipo() + " não existe mais.", e);
            }
            throw e;
        }
    }

    public Optional<T> buscarPorId(ID id) {
        return Optional.ofNullable(banco.emTransacao(em -> em.find(tipo, id)));
    }

    /** Lista todas as entidades em ordem de id. */
    public List<T> listarTodos() {
        return banco.emTransacao(em -> em
                .createQuery("select e from " + entidade(em) + " e order by e.id", tipo)
                .getResultList());
    }

    /**
     * Lista as entidades cujo atributo é igual ao valor, em ordem de id. Com valor nulo, lista as
     * que não têm valor nesse atributo.
     *
     * @param atributo nome do atributo mapeado, como {@code "execucao"}
     * @throws IllegalArgumentException se o atributo não existir na entidade
     */
    public List<T> listarPor(String atributo, Object valor) {
        return banco.emTransacao(em -> {
            // Só nomes de atributos mapeados chegam ao JPQL; o valor vai sempre como parâmetro.
            em.getMetamodel().entity(tipo).getAttribute(atributo);
            String consulta = "select e from " + entidade(em) + " e where e." + atributo;
            if (valor == null) {
                return em.createQuery(consulta + " is null order by e.id", tipo).getResultList();
            }
            return em.createQuery(consulta + " = :valor order by e.id", tipo)
                    .setParameter("valor", valor)
                    .getResultList();
        });
    }

    /**
     * Remove a entidade. As dependentes são apagadas em cascata pelo próprio banco.
     *
     * @return {@code false} se não havia entidade com esse id
     * @throws RegistroEmUsoException se outro registro impede a remoção
     */
    public boolean remover(ID id) {
        try {
            return banco.emTransacao(em -> {
                T encontrada = em.find(tipo, id);
                if (encontrada == null) {
                    return false;
                }
                em.remove(encontrada);
                return true;
            });
        } catch (PersistenceException e) {
            if (ViolacaoDeRestricao.chaveEstrangeira(e)) {
                throw new RegistroEmUsoException(
                        "Este " + nomeDoTipo() + " está em uso por outro registro e não pode ser removido.", e);
            }
            throw e;
        }
    }

    private Object idDe(EntityManager em, T entidade) {
        return em.getEntityManagerFactory().getPersistenceUnitUtil().getIdentifier(entidade);
    }

    private String entidade(EntityManager em) {
        return em.getMetamodel().entity(tipo).getName();
    }

    private String nomeDoTipo() {
        return tipo.getSimpleName().toLowerCase();
    }
}
