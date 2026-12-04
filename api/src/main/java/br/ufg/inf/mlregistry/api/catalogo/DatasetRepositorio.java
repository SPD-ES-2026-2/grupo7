package br.ufg.inf.mlregistry.api.catalogo;

import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Acesso à coleção {@code datasets}.
 */
public interface DatasetRepositorio extends MongoRepository<Dataset, String> {

    Optional<Dataset> findByHashSha256(String hashSha256);

    boolean existsByNomeAndVersao(String nome, String versao);
}
