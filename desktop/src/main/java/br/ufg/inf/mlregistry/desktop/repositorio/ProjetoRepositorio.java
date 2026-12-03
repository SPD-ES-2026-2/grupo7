package br.ufg.inf.mlregistry.desktop.repositorio;

import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.modelo.Projeto;
import jakarta.persistence.PersistenceException;
import java.sql.SQLException;
import java.util.List;

/**
 * Acesso aos projetos no SQLite.
 */
public class ProjetoRepositorio {

    private final BancoSqlite banco;

    public ProjetoRepositorio(BancoSqlite banco) {
        this.banco = banco;
    }

    /**
     * Grava um projeto novo e o devolve com o id gerado.
     *
     * @throws NomeRepetidoException se já existir um projeto com o mesmo nome
     */
    public Projeto salvar(Projeto projeto) {
        try {
            return banco.emTransacao(em -> {
                em.persist(projeto);
                return projeto;
            });
        } catch (PersistenceException e) {
            if (violouUnicidade(e)) {
                throw new NomeRepetidoException(projeto.getNome(), e);
            }
            throw e;
        }
    }

    /**
     * Lista todos os projetos em ordem de nome.
     */
    public List<Projeto> listarTodos() {
        return banco.emTransacao(em -> em
                .createQuery("select p from Projeto p order by p.nome", Projeto.class)
                .getResultList());
    }

    private static boolean violouUnicidade(Throwable erro) {
        for (Throwable causa = erro; causa != null; causa = causa.getCause()) {
            if (causa instanceof SQLException sql && sql.getMessage() != null
                    && sql.getMessage().contains("UNIQUE constraint failed")) {
                return true;
            }
        }
        return false;
    }
}
