package br.ufg.inf.mlregistry.api.catalogo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.ufg.inf.mlregistry.api.erro.ConflitoException;
import br.ufg.inf.mlregistry.api.erro.RecursoNaoEncontradoException;
import br.ufg.inf.mlregistry.comum.TarefaML;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * Regras do serviço de modelos contra o MongoDB do docker compose.
 */
@DataMongoTest
@Import({IndicesDoCatalogo.class, NumeracaoDeVersoes.class, ModeloServico.class, RelogioDeTeste.class})
class ModeloServicoTest {

    private static final String ID_INEXISTENTE = "6750a1c2e4b0f3a1d2c3b4a5";

    @Autowired
    private MongoTemplate mongo;
    @Autowired
    private IndicesDoCatalogo indices;
    @Autowired
    private NumeracaoDeVersoes numeracao;
    @Autowired
    private VersaoRepositorio versoes;
    @Autowired
    private ModeloServico servico;

    @BeforeEach
    void limparBanco() {
        mongo.getDb().drop();
        indices.criar();
    }

    @Test
    void criaModeloComADataDoRelogioESemVersoes() {
        Modelo criado = servico.criar(requisicao("churn-classifier"));

        assertThat(criado.id()).isNotNull();
        assertThat(criado.criadoEm()).isEqualTo(RelogioDeTeste.AGORA);
        assertThat(criado.ultimaVersao()).isZero();
    }

    @Test
    void recusaNomeRepetido() {
        servico.criar(requisicao("churn-classifier"));

        assertThatThrownBy(() -> servico.criar(requisicao("churn-classifier")))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("churn-classifier");
    }

    @Test
    void listaTodosEmOrdemDeNomeOuFiltraPorNome() {
        servico.criar(requisicao("fraude"));
        servico.criar(requisicao("churn"));

        assertThat(servico.listar(null)).extracting(Modelo::nome).containsExactly("churn", "fraude");
        assertThat(servico.listar("fraude")).extracting(Modelo::nome).containsExactly("fraude");
        assertThat(servico.listar("outro")).isEmpty();
    }

    @Test
    void buscarModeloInexistenteDaNaoEncontrado() {
        assertThatThrownBy(() -> servico.buscar(ID_INEXISTENTE))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void atualizaSemMexerNaNumeracaoNemNaData() {
        String id = servico.criar(requisicao("churn")).id();
        numeracao.proximoNumero(id);

        Modelo atualizado = servico.atualizar(id,
                new ModeloRequisicao("churn-v2", TarefaML.REGRESSAO, "nova descrição", "retencao"));

        assertThat(atualizado.nome()).isEqualTo("churn-v2");
        assertThat(atualizado.tarefa()).isEqualTo(TarefaML.REGRESSAO);
        assertThat(atualizado.ultimaVersao()).isEqualTo(1);
        assertThat(atualizado.criadoEm()).isEqualTo(RelogioDeTeste.AGORA);
        assertThat(servico.buscar(id)).isEqualTo(atualizado);
    }

    @Test
    void atualizarMantendoOProprioNomeNaoEConflito() {
        String id = servico.criar(requisicao("churn")).id();

        assertThat(servico.atualizar(id, requisicao("churn")).nome()).isEqualTo("churn");
    }

    @Test
    void atualizarParaONomeDeOutroModeloDaConflito() {
        servico.criar(requisicao("churn"));
        String id = servico.criar(requisicao("fraude")).id();

        assertThatThrownBy(() -> servico.atualizar(id, requisicao("churn")))
                .isInstanceOf(ConflitoException.class);
    }

    @Test
    void atualizarModeloInexistenteDaNaoEncontrado() {
        assertThatThrownBy(() -> servico.atualizar(ID_INEXISTENTE, requisicao("churn")))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void atualizarModeloInexistenteComONomeDeOutroDaNaoEncontrado() {
        servico.criar(requisicao("churn"));

        assertThatThrownBy(() -> servico.atualizar(ID_INEXISTENTE, requisicao("churn")))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void removeOModeloESuasVersoes() {
        String id = servico.criar(requisicao("churn")).id();
        versoes.save(Versao.nova(id, 1, "artefatos/churn.joblib", null, null, null, null, RelogioDeTeste.AGORA));

        servico.remover(id);

        assertThat(servico.listar(null)).isEmpty();
        assertThat(versoes.count()).isZero();
    }

    @Test
    void removerModeloInexistenteDaNaoEncontrado() {
        assertThatThrownBy(() -> servico.remover(ID_INEXISTENTE))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    private static ModeloRequisicao requisicao(String nome) {
        return new ModeloRequisicao(nome, TarefaML.CLASSIFICACAO, "Prevê cancelamento de clientes", "churn");
    }
}
