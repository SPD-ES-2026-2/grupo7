package br.ufg.inf.mlregistry.api.catalogo;

import br.ufg.inf.mlregistry.comum.TarefaML;
import java.time.Instant;
import java.util.Objects;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Modelo do catálogo. As versões ficam na coleção {@code versoes}, ligadas por {@code modeloId}.
 *
 * @param ultimaVersao último número de versão gerado; incrementado de forma atômica por
 *                     {@link NumeracaoDeVersoes}
 */
@Document("modelos")
public record Modelo(
        @Id String id,
        String nome,
        TarefaML tarefa,
        String descricao,
        String projeto,
        int ultimaVersao,
        Instant criadoEm) {

    public Modelo {
        Objects.requireNonNull(nome, "nome");
        Objects.requireNonNull(tarefa, "tarefa");
        Objects.requireNonNull(criadoEm, "criadoEm");
    }

    /** Cria um modelo ainda sem id e sem versões. */
    public static Modelo novo(String nome, TarefaML tarefa, String descricao, String projeto, Instant criadoEm) {
        return new Modelo(null, nome, tarefa, descricao, projeto, 0, criadoEm);
    }

    /** Usado pelo Spring Data para devolver o documento com o id gerado. */
    public Modelo withId(String novoId) {
        return new Modelo(novoId, nome, tarefa, descricao, projeto, ultimaVersao, criadoEm);
    }
}
