package br.ufg.inf.mlregistry.desktop.repositorio;

import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.modelo.Projeto;
import java.util.Comparator;
import java.util.List;

/**
 * Acesso aos projetos no SQLite.
 */
public class ProjetoRepositorio extends Repositorio<Projeto, Long> {

    public ProjetoRepositorio(BancoSqlite banco) {
        super(banco, Projeto.class, "o projeto");
    }

    /**
     * Grava o projeto e o devolve com o id gerado.
     *
     * @throws NomeRepetidoException se já existir um projeto com o mesmo nome
     */
    @Override
    public Projeto salvar(Projeto projeto) {
        try {
            return super.salvar(projeto);
        } catch (RegistroRepetidoException e) {
            throw new NomeRepetidoException(projeto.getNome(), e);
        }
    }

    /** Lista todos os projetos em ordem de nome. */
    @Override
    public List<Projeto> listarTodos() {
        return super.listarTodos().stream().sorted(Comparator.comparing(Projeto::getNome)).toList();
    }
}
