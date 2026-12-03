package br.ufg.inf.mlregistry.api.catalogo;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import java.util.OptionalInt;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Gera o número da próxima versão de um modelo, incrementando {@code modelos.ultimaVersao}
 * numa única operação atômica do MongoDB ({@code findAndModify} com {@code $inc}).
 */
@Component
public class NumeracaoDeVersoes {

    private final MongoOperations mongo;

    public NumeracaoDeVersoes(MongoOperations mongo) {
        this.mongo = mongo;
    }

    /**
     * @return o novo número, ou vazio se o modelo não existir
     */
    public OptionalInt proximoNumero(String modeloId) {
        Modelo atualizado = mongo.findAndModify(
                query(where("id").is(modeloId)),
                new Update().inc("ultimaVersao", 1),
                FindAndModifyOptions.options().returnNew(true),
                Modelo.class);
        return atualizado == null ? OptionalInt.empty() : OptionalInt.of(atualizado.ultimaVersao());
    }
}
