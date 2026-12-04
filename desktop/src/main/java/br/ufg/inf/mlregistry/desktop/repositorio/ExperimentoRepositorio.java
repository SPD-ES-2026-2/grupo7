package br.ufg.inf.mlregistry.desktop.repositorio;

import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.modelo.Experimento;
import java.util.List;

/**
 * Acesso aos experimentos no SQLite.
 */
public class ExperimentoRepositorio extends Repositorio<Experimento, Long> {

    public ExperimentoRepositorio(BancoSqlite banco) {
        super(banco, Experimento.class, "o experimento");
    }

    /**
     * @throws RegistroRepetidoException se o projeto já tiver um experimento com o mesmo nome
     */
    @Override
    public Experimento salvar(Experimento experimento) {
        try {
            return super.salvar(experimento);
        } catch (RegistroRepetidoException e) {
            throw new RegistroRepetidoException(
                    "Já existe um experimento chamado \"" + experimento.getNome() + "\" neste projeto.", e);
        }
    }

    /**
     * @throws RegistroEmUsoException se alguma execução do experimento tiver sido promovida
     */
    @Override
    public boolean remover(Long id) {
        try {
            return super.remover(id);
        } catch (RegistroEmUsoException e) {
            throw new RegistroEmUsoException(
                    "Não foi possível remover o experimento: ele tem uma execução promovida a versão do catálogo.", e);
        }
    }

    /** Lista os experimentos já com o projeto carregado, em ordem de projeto e nome. */
    public List<Experimento> listarComProjeto() {
        return ler(em -> em.createQuery(
                        "select e from Experimento e join fetch e.projeto p order by p.nome, e.nome", Experimento.class)
                .getResultList());
    }
}
