package br.ufg.inf.mlregistry.api.catalogo;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.stereotype.Component;

/**
 * Cria os índices únicos da seção 4.3 do relatório quando a API sobe.
 *
 * <p>O Spring Data MongoDB não cria índices sozinho por padrão, por isso eles são declarados aqui.
 * A criação é idempotente: um índice que já existe com a mesma definição é mantido.
 */
@Component
public class IndicesDoCatalogo implements InitializingBean {

    /** Tipo BSON 3 é "object": o índice da origem só vale para versões que têm origem. */
    private static final int BSON_OBJETO = 3;

    private final MongoOperations mongo;

    public IndicesDoCatalogo(MongoOperations mongo) {
        this.mongo = mongo;
    }

    @Override
    public void afterPropertiesSet() {
        criar();
    }

    /** Cria (ou confirma) todos os índices do catálogo. */
    public void criar() {
        mongo.indexOps(Modelo.class).createIndex(
                new Index().on("nome", Direction.ASC).unique().named("uk_modelos_nome"));

        IndexOperations versoes = mongo.indexOps(Versao.class);
        versoes.createIndex(new Index()
                .on("modeloId", Direction.ASC).on("numero", Direction.ASC)
                .unique().named("uk_versoes_modelo_numero"));
        versoes.createIndex(new Index()
                .on("origem.instalacaoId", Direction.ASC).on("origem.execucaoId", Direction.ASC)
                .unique()
                .partial(PartialIndexFilter.of(where("origem").type(BSON_OBJETO)))
                .named("uk_versoes_origem"));

        IndexOperations datasets = mongo.indexOps(Dataset.class);
        datasets.createIndex(new Index()
                .on("nome", Direction.ASC).on("versao", Direction.ASC)
                .unique().named("uk_datasets_nome_versao"));
        datasets.createIndex(new Index()
                .on("hashSha256", Direction.ASC).unique().named("uk_datasets_hash"));
    }
}
