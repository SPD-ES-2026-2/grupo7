package br.ufg.inf.mlregistry.integrador;

import br.ufg.inf.mlregistry.comum.Estagio;
import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida.DatasetDoEvento;
import br.ufg.inf.mlregistry.comum.PapelDataset;
import br.ufg.inf.mlregistry.comum.TarefaML;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.StringJoiner;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Chama a API de catálogo por HTTP, com o cliente do próprio JDK. As esperas são curtas para
 * que uma API travada vire erro em poucos segundos, e não um evento parado na fila.
 */
public final class ClienteCatalogo implements Catalogo {

    private static final Duration ESPERA_PELA_CONEXAO = Duration.ofSeconds(2);
    private static final Duration ESPERA_PELA_RESPOSTA = Duration.ofSeconds(5);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final String base;
    private final Duration esperaPelaResposta;
    private final HttpClient http;

    /**
     * @param base endereço da API, sem caminho, como {@code http://localhost:8080}
     */
    public ClienteCatalogo(URI base) {
        this(base, ESPERA_PELA_RESPOSTA);
    }

    /** Permite aos testes uma espera menor pela resposta. */
    ClienteCatalogo(URI base, Duration esperaPelaResposta) {
        this.base = Objects.requireNonNull(base, "base").toString().replaceFirst("/+$", "");
        this.esperaPelaResposta = Objects.requireNonNull(esperaPelaResposta, "esperaPelaResposta");
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(ESPERA_PELA_CONEXAO)
                .build();
    }

    @Override
    public Optional<String> datasetPorHash(String hashSha256) {
        return primeiroId(get("/datasets?hashSha256=" + codificar(hashSha256)));
    }

    @Override
    public String cadastrarDataset(DatasetDoEvento dataset) {
        return post("/datasets", new DatasetCorpo(dataset.nome(), dataset.versao(), dataset.caminho(),
                dataset.numLinhas(), dataset.hashSha256())).get("id").asString();
    }

    @Override
    public Optional<String> modeloPorNome(String nome) {
        return primeiroId(get("/modelos?nome=" + codificar(nome)));
    }

    @Override
    public String criarModelo(String nome, TarefaML tarefa, String projeto) {
        return post("/modelos", new ModeloCorpo(nome, tarefa, null, projeto)).get("id").asString();
    }

    @Override
    public VersaoRegistrada criarVersao(String modeloId, EventoVersaoPromovida evento) {
        EventoVersaoPromovida.Dados dados = evento.dados();
        VersaoCorpo corpo = new VersaoCorpo(dados.artefatoUri(), dados.metricas(), dados.parametros(),
                dados.datasets().stream().map(d -> new DatasetUsadoCorpo(d.hashSha256(), d.papel())).toList(),
                new OrigemCorpo(dados.instalacaoId(), dados.execucaoId(), evento.eventoId()));
        return versao(post("/modelos/" + codificar(modeloId) + "/versoes", corpo));
    }

    @Override
    public Optional<VersaoRegistrada> versaoPorOrigem(String instalacaoId, long execucaoId) {
        JsonNode lista = get("/versoes?instalacaoId=" + codificar(instalacaoId) + "&execucaoId=" + execucaoId);
        return lista.isArray() && !lista.isEmpty() ? Optional.of(versao(lista.get(0))) : Optional.empty();
    }

    private static VersaoRegistrada versao(JsonNode versao) {
        return new VersaoRegistrada(versao.get("id").asString(), versao.get("numero").asInt(),
                Estagio.valueOf(versao.get("estagio").asString()));
    }

    private JsonNode get(String caminho) {
        return enviar("GET " + caminho, HttpRequest.newBuilder(URI.create(base + caminho)).GET());
    }

    private JsonNode post(String caminho, Object corpo) {
        HttpRequest.Builder requisicao = HttpRequest.newBuilder(URI.create(base + caminho))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(corpo)));
        return enviar("POST " + caminho, requisicao);
    }

    private JsonNode enviar(String descricao, HttpRequest.Builder requisicao) {
        HttpResponse<String> resposta;
        try {
            resposta = http.send(requisicao.timeout(esperaPelaResposta).header("Accept", "application/json").build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new ApiForaDoArException(descricao + ": a API em " + base + " não respondeu ("
                    + e.getClass().getSimpleName() + ")", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiForaDoArException(descricao + ": a espera pela API foi interrompida", e);
        }
        if (resposta.statusCode() / 100 != 2) {
            throw new RespostaDeErroException(descricao, resposta.statusCode(), detalhe(resposta.body()));
        }
        return JSON.readTree(resposta.body());
    }

    private static Optional<String> primeiroId(JsonNode lista) {
        return lista.isArray() && !lista.isEmpty() ? Optional.of(lista.get(0).get("id").asString()) : Optional.empty();
    }

    /**
     * O {@code detail} do problem+json da API (RFC 9457), seguido dos campos inválidos, quando a
     * resposta os traz em {@code campos}; ou o corpo cru, se não for JSON.
     */
    private static String detalhe(String corpo) {
        JsonNode problema;
        try {
            problema = JSON.readTree(corpo);
        } catch (JacksonException e) {
            return corpo;
        }
        JsonNode detail = problema.get("detail");
        if (detail == null) {
            return corpo;
        }
        JsonNode campos = problema.get("campos");
        if (campos == null || !campos.isObject() || campos.isEmpty()) {
            return detail.asString();
        }
        StringJoiner lista = new StringJoiner("; ", " (", ")");
        campos.properties().forEach(campo -> lista.add(campo.getKey() + ": " + campo.getValue().asString()));
        return detail.asString() + lista;
    }

    private static String codificar(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8).replace("+", "%20");
    }

    record DatasetCorpo(String nome, String versao, String caminho, Long numLinhas, String hashSha256) {
    }

    record ModeloCorpo(String nome, TarefaML tarefa, String descricao, String projeto) {
    }

    record DatasetUsadoCorpo(String hashSha256, PapelDataset papel) {
    }

    record OrigemCorpo(String instalacaoId, long execucaoId, String eventoId) {
    }

    record VersaoCorpo(String artefatoUri, Map<String, Double> metricasResumo, Map<String, String> parametros,
            List<DatasetUsadoCorpo> datasets, OrigemCorpo origem) {
    }
}
