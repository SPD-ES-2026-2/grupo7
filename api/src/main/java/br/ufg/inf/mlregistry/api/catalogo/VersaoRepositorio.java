package br.ufg.inf.mlregistry.api.catalogo;

import br.ufg.inf.mlregistry.comum.Estagio;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Acesso à coleção {@code versoes}.
 */
public interface VersaoRepositorio extends MongoRepository<Versao, String> {

    List<Versao> findByModeloIdOrderByNumeroAsc(String modeloId);

    List<Versao> findByModeloIdAndEstagioOrderByNumeroAsc(String modeloId, Estagio estagio);

    /** Diz se a execução de origem já virou versão, para a API responder 409 antes de gastar um número. */
    boolean existsByOrigemInstalacaoIdAndOrigemExecucaoId(String instalacaoId, Long execucaoId);

    List<Versao> findByOrigemInstalacaoIdOrderByOrigemExecucaoIdAsc(String instalacaoId);

    List<Versao> findByOrigemInstalacaoIdAndOrigemExecucaoId(String instalacaoId, Long execucaoId);

    void deleteByModeloId(String modeloId);
}
