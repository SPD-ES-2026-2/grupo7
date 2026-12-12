package br.ufg.inf.mlregistry.api.catalogo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.ufg.inf.mlregistry.api.erro.ConflitoException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * Regras do serviço de datasets contra o MongoDB do docker compose.
 */
@DataMongoTest
@Import({IndicesDoCatalogo.class, DatasetServico.class})
class DatasetServicoTest {

    private static final String HASH_A = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08";
    private static final String HASH_B = "60303ae22b998861bce3b28f33eec1be758a213c86c93c076dbe9f558c11c752";

    @Autowired
    private MongoTemplate mongo;
    @Autowired
    private IndicesDoCatalogo indices;
    @Autowired
    private DatasetServico servico;

    @BeforeEach
    void limparBanco() {
        mongo.getDb().drop();
        indices.criar();
    }

    @Test
    void cadastraDataset() {
        Dataset criado = servico.criar(requisicao("clientes", "2.1", HASH_A));

        assertThat(criado.id()).isNotNull();
        assertThat(criado.numLinhas()).isEqualTo(10_000L);
    }

    @Test
    void cadastraDatasetSemNumeroDeLinhas() {
        Dataset criado = servico.criar(new DatasetRequisicao("clientes", "2.1", "data/clientes.parquet", null, HASH_A));

        assertThat(servico.listar(HASH_A)).singleElement()
                .satisfies(lido -> {
                    assertThat(lido.id()).isEqualTo(criado.id());
                    assertThat(lido.numLinhas()).isNull();
                });
    }

    @Test
    void recusaHashRepetido() {
        servico.criar(requisicao("clientes", "2.1", HASH_A));

        assertThatThrownBy(() -> servico.criar(requisicao("clientes", "2.2", HASH_A)))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining(HASH_A);
    }

    @Test
    void recusaNomeEVersaoRepetidos() {
        servico.criar(requisicao("clientes", "2.1", HASH_A));

        assertThatThrownBy(() -> servico.criar(requisicao("clientes", "2.1", HASH_B)))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("clientes")
                .hasMessageContaining("2.1");
    }

    @Test
    void listaTodosEmOrdemOuFiltraPorHash() {
        servico.criar(requisicao("pedidos", "1.0", HASH_A));
        servico.criar(requisicao("clientes", "2.1", HASH_B));

        assertThat(servico.listar(null)).extracting(Dataset::nome).containsExactly("clientes", "pedidos");
        assertThat(servico.listar(HASH_A)).extracting(Dataset::nome).containsExactly("pedidos");
    }

    private static DatasetRequisicao requisicao(String nome, String versao, String hash) {
        return new DatasetRequisicao(nome, versao, "data/" + nome + ".parquet", 10_000L, hash);
    }
}
