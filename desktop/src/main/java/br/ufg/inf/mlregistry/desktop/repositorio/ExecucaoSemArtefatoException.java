package br.ufg.inf.mlregistry.desktop.repositorio;

/**
 * A execução não tem URI de artefato e por isso não pode virar versão: no catálogo, a versão
 * aponta para o artefato do modelo, e a API exige esse campo.
 */
public class ExecucaoSemArtefatoException extends RuntimeException {

    public ExecucaoSemArtefatoException(Long execucaoId) {
        super("A execução nº " + execucaoId + " não tem URI de artefato. Informe o artefato e salve a execução "
                + "antes de promovê-la: a versão do catálogo aponta para ele.");
    }
}
