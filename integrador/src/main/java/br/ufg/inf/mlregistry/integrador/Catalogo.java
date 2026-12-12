package br.ufg.inf.mlregistry.integrador;

import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida.DatasetDoEvento;
import br.ufg.inf.mlregistry.comum.TarefaML;
import java.util.Optional;

/**
 * Operações da API de catálogo de que a rota de promoção precisa (seção 4.7).
 *
 * <p>Toda operação pode lançar {@link ApiForaDoArException}, quando a API não responde, ou
 * {@link RespostaDeErroException}, quando ela responde com um código de erro.
 */
public interface Catalogo {

    /** Id do dataset com este hash SHA-256, se ele já estiver cadastrado. */
    Optional<String> datasetPorHash(String hashSha256);

    /** Cadastra o dataset e devolve o id gerado pela API. */
    String cadastrarDataset(DatasetDoEvento dataset);

    /** Id do modelo com este nome, se ele já existir. */
    Optional<String> modeloPorNome(String nome);

    /** Cria o modelo e devolve o id gerado pela API. */
    String criarModelo(String nome, TarefaML tarefa, String projeto);

    /**
     * Cria a versão do modelo a partir do evento, com a origem {@code (instalacaoId, execucaoId)}
     * e o {@code eventoId}. Os datasets do evento já precisam estar cadastrados.
     */
    VersaoRegistrada criarVersao(String modeloId, EventoVersaoPromovida evento);

    /** A versão que veio da execução {@code execucaoId} da instalação, se ela já tiver sido registrada. */
    Optional<VersaoRegistrada> versaoPorOrigem(String instalacaoId, long execucaoId);
}
