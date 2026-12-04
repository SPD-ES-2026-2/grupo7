package br.ufg.inf.mlregistry.comum;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Evento canônico publicado quando uma execução do desktop é promovida a versão de modelo.
 *
 * <p>O formato não depende do SQLite nem do MongoDB (seção 4.4 do relatório). O par
 * {@code (instalacaoId, execucaoId)} é a chave natural da versão, e {@code eventoId}
 * se repete quando o desktop reenvia o mesmo evento.
 *
 * @param eventoId      identificador único do evento (UUID)
 * @param tipo          sempre {@link #TIPO}
 * @param versaoEsquema versão do formato, para o integrador recusar formatos que não conhece
 * @param ocorridoEm    instante da promoção
 * @param origem        quem publicou o evento
 * @param dados         conteúdo da promoção
 */
public record EventoVersaoPromovida(
        String eventoId,
        String tipo,
        int versaoEsquema,
        Instant ocorridoEm,
        String origem,
        Dados dados) {

    public static final String TIPO = "VersaoPromovida";
    public static final int VERSAO_ESQUEMA = 1;
    public static final String ORIGEM_DESKTOP = "desktop";
    /** Canal do Redis Pub/Sub em que o desktop publica e o integrador assina. */
    public static final String CANAL = "mlregistry.eventos";

    public EventoVersaoPromovida {
        Objects.requireNonNull(eventoId, "eventoId");
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(ocorridoEm, "ocorridoEm");
        Objects.requireNonNull(origem, "origem");
        Objects.requireNonNull(dados, "dados");
    }

    /**
     * Cria um evento novo, com identificador aleatório e o instante do relógio informado.
     */
    public static EventoVersaoPromovida novo(Dados dados, Clock relogio) {
        return new EventoVersaoPromovida(
                UUID.randomUUID().toString(), TIPO, VERSAO_ESQUEMA, relogio.instant(), ORIGEM_DESKTOP, dados);
    }

    /**
     * Conteúdo da promoção: a execução de origem, o modelo e os dados usados no treino.
     */
    public record Dados(
            String instalacaoId,
            long execucaoId,
            String projeto,
            String experimento,
            String modeloNome,
            TarefaML tarefa,
            String artefatoUri,
            Map<String, String> parametros,
            Map<String, Double> metricas,
            List<DatasetDoEvento> datasets) {

        public Dados {
            Objects.requireNonNull(instalacaoId, "instalacaoId");
            Objects.requireNonNull(modeloNome, "modeloNome");
            Objects.requireNonNull(tarefa, "tarefa");
            parametros = parametros == null ? Map.of() : Map.copyOf(parametros);
            metricas = metricas == null ? Map.of() : Map.copyOf(metricas);
            datasets = datasets == null ? List.of() : List.copyOf(datasets);
        }
    }

    /**
     * Dataset usado na execução, com o necessário para o integrador achá-lo pelo hash
     * ou cadastrá-lo no catálogo. {@code numLinhas} é nulo quando o número de linhas não foi
     * informado no desktop.
     */
    public record DatasetDoEvento(
            String nome,
            String versao,
            String caminho,
            Long numLinhas,
            String hashSha256,
            PapelDataset papel) {

        public DatasetDoEvento {
            Objects.requireNonNull(hashSha256, "hashSha256");
            Objects.requireNonNull(papel, "papel");
        }
    }
}
