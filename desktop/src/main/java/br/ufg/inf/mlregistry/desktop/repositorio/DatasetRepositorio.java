package br.ufg.inf.mlregistry.desktop.repositorio;

import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.modelo.Dataset;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Acesso aos datasets no SQLite. O hash e o par nome e versão são únicos.
 */
public class DatasetRepositorio extends Repositorio<Dataset, Long> {

    public DatasetRepositorio(BancoSqlite banco) {
        super(banco, Dataset.class, "o dataset");
    }

    /**
     * @throws RegistroRepetidoException se o arquivo (hash) ou o par nome e versão já estiverem
     *                                   cadastrados em outro dataset; a mensagem diz qual dos dois
     * @throws RegistroEmUsoException    se o hash mudar num dataset usado por alguma execução: a
     *                                   execução continuaria apontando para o dataset, mas com
     *                                   outros dados
     */
    @Override
    public Dataset salvar(Dataset dataset) {
        conferirTrocaDeArquivo(dataset);
        try {
            return super.salvar(dataset);
        } catch (RegistroRepetidoException e) {
            throw new RegistroRepetidoException(motivoDaRepeticao(dataset), e);
        }
    }

    /**
     * @throws RegistroEmUsoException se alguma execução usar o dataset
     */
    @Override
    public boolean remover(Long id) {
        try {
            return super.remover(id);
        } catch (RegistroEmUsoException e) {
            String descricao = buscarPorId(id).map(DatasetRepositorio::descrever).orElse("O dataset");
            throw new RegistroEmUsoException(
                    descricao + " é usado por alguma execução e não pode ser removido.", e);
        }
    }

    /** Lista os datasets em ordem de nome e versão. */
    @Override
    public List<Dataset> listarTodos() {
        return super.listarTodos().stream()
                .sorted(Comparator.comparing(Dataset::getNome).thenComparing(Dataset::getVersao))
                .toList();
    }

    private void conferirTrocaDeArquivo(Dataset dataset) {
        if (dataset.getId() == null) {
            return;
        }
        buscarPorId(dataset.getId())
                .filter(gravado -> !gravado.getHashSha256().equals(dataset.getHashSha256()))
                .filter(gravado -> usadoPorExecucao(gravado.getId()))
                .ifPresent(gravado -> {
                    throw new RegistroEmUsoException(descrever(gravado)
                            + " é usado por alguma execução e não pode trocar de arquivo."
                            + " Cadastre o arquivo novo como outra versão.", null);
                });
    }

    private boolean usadoPorExecucao(Long datasetId) {
        return ler(em -> em.createQuery(
                        "select count(v) from ExecucaoDataset v where v.dataset.id = :id", Long.class)
                .setParameter("id", datasetId)
                .getSingleResult()) > 0;
    }

    private String motivoDaRepeticao(Dataset dataset) {
        return listarPor("hashSha256", dataset.getHashSha256()).stream()
                .filter(outro -> !Objects.equals(outro.getId(), dataset.getId()))
                .findFirst()
                .map(outro -> "Este arquivo já está cadastrado como o dataset \"" + outro.getNome()
                        + "\" versão " + outro.getVersao() + ".")
                .orElse("Já existe o dataset \"" + dataset.getNome() + "\" na versão " + dataset.getVersao() + ".");
    }

    private static String descrever(Dataset dataset) {
        return "O dataset \"" + dataset.getNome() + "\" versão " + dataset.getVersao();
    }
}
