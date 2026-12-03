package br.ufg.inf.mlregistry.api.catalogo;

import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Acesso à coleção {@code modelos}.
 */
public interface ModeloRepositorio extends MongoRepository<Modelo, String> {

    Optional<Modelo> findByNome(String nome);
}
