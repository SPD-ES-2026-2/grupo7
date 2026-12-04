package br.ufg.inf.mlregistry.api.catalogo;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import br.ufg.inf.mlregistry.api.erro.ConflitoException;
import br.ufg.inf.mlregistry.api.erro.RecursoNaoEncontradoException;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * Casos de uso dos modelos do catálogo.
 */
@Service
public class ModeloServico {

    private final ModeloRepositorio modelos;
    private final VersaoRepositorio versoes;
    private final MongoOperations mongo;
    private final Clock relogio;

    public ModeloServico(ModeloRepositorio modelos, VersaoRepositorio versoes, MongoOperations mongo, Clock relogio) {
        this.modelos = modelos;
        this.versoes = versoes;
        this.mongo = mongo;
        this.relogio = relogio;
    }

    /** Lista todos os modelos em ordem de nome, ou só o de nome igual ao filtro. */
    public List<Modelo> listar(String nome) {
        if (nome != null && !nome.isBlank()) {
            return modelos.findByNome(nome).stream().toList();
        }
        return modelos.findAll(Sort.by("nome"));
    }

    public Modelo buscar(String id) {
        return modelos.findById(id).orElseThrow(() -> naoEncontrado(id));
    }

    public Modelo criar(ModeloRequisicao dados) {
        if (modelos.findByNome(dados.nome()).isPresent()) {
            throw nomeRepetido(dados.nome());
        }
        return modelos.save(Modelo.novo(dados.nome(), dados.tarefa(), dados.descricao(), dados.projeto(),
                relogio.instant()));
    }

    /**
     * Altera só os campos descritivos, com {@code $set}, para não sobrescrever {@code ultimaVersao}
     * se uma versão for criada ao mesmo tempo.
     */
    public Modelo atualizar(String id, ModeloRequisicao dados) {
        if (!modelos.existsById(id)) {
            throw naoEncontrado(id);
        }
        Optional<Modelo> outroComONome = modelos.findByNome(dados.nome()).filter(m -> !m.id().equals(id));
        if (outroComONome.isPresent()) {
            throw nomeRepetido(dados.nome());
        }
        Update alteracao = new Update()
                .set("nome", dados.nome())
                .set("tarefa", dados.tarefa())
                .set("descricao", dados.descricao())
                .set("projeto", dados.projeto());
        Modelo atualizado = mongo.findAndModify(query(where("id").is(id)), alteracao,
                FindAndModifyOptions.options().returnNew(true), Modelo.class);
        if (atualizado == null) {
            throw naoEncontrado(id);
        }
        return atualizado;
    }

    /**
     * Remove o modelo e depois as suas versões. Nessa ordem, uma versão criada ao mesmo tempo não
     * consegue mais número ({@link NumeracaoDeVersoes} não acha o modelo) e recebe 404.
     */
    public void remover(String id) {
        if (!modelos.existsById(id)) {
            throw naoEncontrado(id);
        }
        modelos.deleteById(id);
        versoes.deleteByModeloId(id);
    }

    static RecursoNaoEncontradoException naoEncontrado(String id) {
        return new RecursoNaoEncontradoException("Modelo " + id + " não encontrado.");
    }

    private static ConflitoException nomeRepetido(String nome) {
        return new ConflitoException("Já existe um modelo com o nome " + nome + ".");
    }
}
