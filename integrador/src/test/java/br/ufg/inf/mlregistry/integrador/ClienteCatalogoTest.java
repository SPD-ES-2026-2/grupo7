package br.ufg.inf.mlregistry.integrador;

import static br.ufg.inf.mlregistry.integrador.EventosDeTeste.HASH_A;
import static br.ufg.inf.mlregistry.integrador.EventosDeTeste.INSTALACAO;
import static br.ufg.inf.mlregistry.integrador.EventosDeTeste.dataset;
import static br.ufg.inf.mlregistry.integrador.EventosDeTeste.evento;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.ufg.inf.mlregistry.comum.Estagio;
import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import br.ufg.inf.mlregistry.comum.PapelDataset;
import br.ufg.inf.mlregistry.comum.TarefaML;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cliente HTTP da API de catálogo contra um servidor HTTP falso, do próprio JDK, que responde o
 * que cada teste programa e guarda as requisições recebidas.
 */
class ClienteCatalogoTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final List<Requisicao> recebidas = new CopyOnWriteArrayList<>();
    private final Map<String, Resposta> respostas = new ConcurrentHashMap<>();
    private HttpServer servidor;
    private ClienteCatalogo cliente;

    record Requisicao(String metodo, String alvo, String tipoDoCorpo, String corpo) {
        JsonNode json() {
            return JSON.readTree(corpo);
        }
    }

    record Resposta(int status, String corpo, Duration atraso) {
        Resposta(int status, String corpo) {
            this(status, corpo, Duration.ZERO);
        }
    }

    @BeforeEach
    void subirServidor() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        servidor.createContext("/", troca -> {
            URI uri = troca.getRequestURI();
            recebidas.add(new Requisicao(troca.getRequestMethod(),
                    uri.getRawPath() + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery()),
                    troca.getRequestHeaders().getFirst("Content-Type"),
                    new String(troca.getRequestBody().readAllBytes(), UTF_8)));
            Resposta resposta = respostas.getOrDefault(troca.getRequestMethod() + " " + uri.getPath(),
                    new Resposta(404, "{\"detail\":\"rota não programada no teste\"}"));
            try {
                Thread.sleep(resposta.atraso());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] corpo = resposta.corpo().getBytes(UTF_8);
            troca.getResponseHeaders().add("Content-Type",
                    resposta.status() >= 400 ? "application/problem+json" : "application/json");
            troca.sendResponseHeaders(resposta.status(), corpo.length);
            try (OutputStream saida = troca.getResponseBody()) {
                saida.write(corpo);
            }
        });
        servidor.start();
        cliente = new ClienteCatalogo(URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/"),
                Duration.ofSeconds(1));
    }

    @AfterEach
    void pararServidor() {
        servidor.stop(0);
    }

    @Test
    void datasetCadastradoEEncontradoPeloHash() {
        respostas.put("GET /datasets", new Resposta(200, "[{\"id\":\"d1\",\"hashSha256\":\"" + HASH_A + "\"}]"));

        assertThat(cliente.datasetPorHash(HASH_A)).contains("d1");
        assertThat(recebidas).singleElement()
                .satisfies(r -> assertThat(r.alvo()).isEqualTo("/datasets?hashSha256=" + HASH_A));
    }

    @Test
    void datasetNaoCadastradoVemVazio() {
        respostas.put("GET /datasets", new Resposta(200, "[]"));

        assertThat(cliente.datasetPorHash(HASH_A)).isEmpty();
    }

    @Test
    void cadastroDeDatasetEnviaOsCamposDoEvento() {
        respostas.put("POST /datasets", new Resposta(201, "{\"id\":\"d2\"}"));

        String id = cliente.cadastrarDataset(dataset("clientes", HASH_A, PapelDataset.TREINO));

        assertThat(id).isEqualTo("d2");
        Requisicao requisicao = recebidas.getFirst();
        assertThat(requisicao.tipoDoCorpo()).isEqualTo("application/json");
        JsonNode corpo = requisicao.json();
        assertThat(corpo.get("nome").asString()).isEqualTo("clientes");
        assertThat(corpo.get("versao").asString()).isEqualTo("1.0");
        assertThat(corpo.get("caminho").asString()).isEqualTo("data/clientes.parquet");
        assertThat(corpo.get("numLinhas").isNull()).isTrue();
        assertThat(corpo.get("hashSha256").asString()).isEqualTo(HASH_A);
    }

    @Test
    void nomeDoModeloVaiCodificadoNaConsulta() {
        respostas.put("GET /modelos", new Resposta(200, "[{\"id\":\"m1\"}]"));

        assertThat(cliente.modeloPorNome("churn classifier/v2&x")).contains("m1");
        assertThat(recebidas.getFirst().alvo()).isEqualTo("/modelos?nome=churn%20classifier%2Fv2%26x");
    }

    @Test
    void criacaoDeModeloEnviaTarefaEProjeto() {
        respostas.put("POST /modelos", new Resposta(201, "{\"id\":\"m2\"}"));

        assertThat(cliente.criarModelo("churn-classifier", TarefaML.CLASSIFICACAO, "churn")).isEqualTo("m2");
        JsonNode corpo = recebidas.getFirst().json();
        assertThat(corpo.get("nome").asString()).isEqualTo("churn-classifier");
        assertThat(corpo.get("tarefa").asString()).isEqualTo("CLASSIFICACAO");
        assertThat(corpo.get("projeto").asString()).isEqualTo("churn");
    }

    @Test
    void criacaoDeVersaoEnviaAOrigemEDevolveNumeroEEstagio() {
        respostas.put("POST /modelos/m1/versoes",
                new Resposta(201, "{\"id\":\"v1\",\"numero\":3,\"estagio\":\"NENHUM\",\"modeloId\":\"m1\"}"));
        EventoVersaoPromovida evento = evento(42, dataset("clientes", HASH_A, PapelDataset.VALIDACAO));

        VersaoRegistrada versao = cliente.criarVersao("m1", evento);

        assertThat(versao).isEqualTo(new VersaoRegistrada("v1", 3, Estagio.NENHUM));
        JsonNode corpo = recebidas.getFirst().json();
        assertThat(corpo.get("artefatoUri").asString()).isEqualTo("artefatos/churn-classifier/execucao-42.joblib");
        assertThat(corpo.get("metricasResumo").get("auc").asDouble()).isEqualTo(0.91);
        assertThat(corpo.get("parametros").get("max_depth").asString()).isEqualTo("6");
        assertThat(corpo.get("datasets").get(0).get("hashSha256").asString()).isEqualTo(HASH_A);
        assertThat(corpo.get("datasets").get(0).get("papel").asString()).isEqualTo("VALIDACAO");
        JsonNode origem = corpo.get("origem");
        assertThat(origem.get("instalacaoId").asString()).isEqualTo(INSTALACAO);
        assertThat(origem.get("execucaoId").asLong()).isEqualTo(42);
        assertThat(origem.get("eventoId").asString()).isEqualTo(evento.eventoId());
    }

    @Test
    void versaoEncontradaPelaOrigem() {
        respostas.put("GET /versoes", new Resposta(200,
                "[{\"id\":\"v7\",\"modeloId\":\"m1\",\"numero\":3,\"estagio\":\"STAGING\"}]"));

        assertThat(cliente.versaoPorOrigem("instalação a", 42)).contains(new VersaoRegistrada("v7", 3, Estagio.STAGING));
        assertThat(recebidas.getFirst().alvo()).isEqualTo("/versoes?instalacaoId=instala%C3%A7%C3%A3o%20a&execucaoId=42");
    }

    @Test
    void origemSemVersaoVemVazia() {
        respostas.put("GET /versoes", new Resposta(200, "[]"));

        assertThat(cliente.versaoPorOrigem(INSTALACAO, 42)).isEmpty();
    }

    @Test
    void respostaDeErroTrazOStatusEODetalheDoProblema() {
        respostas.put("POST /modelos/m1/versoes", new Resposta(409,
                "{\"title\":\"Conflito\",\"status\":409,\"detail\":\"A execução 42 já foi registrada como versão.\"}"));

        assertThatThrownBy(() -> cliente.criarVersao("m1", evento(42)))
                .isInstanceOfSatisfying(RespostaDeErroException.class, e -> assertThat(e.getStatus()).isEqualTo(409))
                .hasMessage("POST /modelos/m1/versoes respondeu 409: A execução 42 já foi registrada como versão.");
    }

    @Test
    void erroDeValidacaoTrazOsCamposInvalidos() {
        respostas.put("POST /datasets", new Resposta(400, "{\"title\":\"Requisição inválida\",\"status\":400,"
                + "\"detail\":\"Um ou mais campos estão inválidos.\",\"campos\":{\"nome\":\"não deve estar em branco\","
                + "\"versao\":\"não deve estar em branco\"}}"));

        assertThatThrownBy(() -> cliente.cadastrarDataset(dataset(null, HASH_A, PapelDataset.TREINO)))
                .hasMessage("POST /datasets respondeu 400: Um ou mais campos estão inválidos. "
                        + "(nome: não deve estar em branco; versao: não deve estar em branco)");
    }

    @Test
    void respostaDeErroSemJsonTrazOCorpo() {
        respostas.put("GET /datasets", new Resposta(502, "Bad Gateway"));

        assertThatThrownBy(() -> cliente.datasetPorHash(HASH_A))
                .isInstanceOfSatisfying(RespostaDeErroException.class, e -> assertThat(e.getStatus()).isEqualTo(502))
                .hasMessageEndingWith("respondeu 502: Bad Gateway");
    }

    @Test
    void apiForaDoArViraApiForaDoArException() throws IOException {
        int portaFechada;
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            portaFechada = socket.getLocalPort();
        }
        ClienteCatalogo semApi = new ClienteCatalogo(URI.create("http://127.0.0.1:" + portaFechada));

        assertThatThrownBy(() -> semApi.modeloPorNome("churn-classifier"))
                .isInstanceOf(ApiForaDoArException.class)
                .hasMessageStartingWith("GET /modelos?nome=churn-classifier: a API em http://127.0.0.1:" + portaFechada);
    }

    @Test
    void apiQueDemoraMaisQueOLimiteViraApiForaDoArException() {
        respostas.put("GET /datasets", new Resposta(200, "[]", Duration.ofSeconds(3)));

        assertThatThrownBy(() -> cliente.datasetPorHash(HASH_A))
                .isInstanceOf(ApiForaDoArException.class)
                .hasCauseInstanceOf(HttpTimeoutException.class);
    }
}
