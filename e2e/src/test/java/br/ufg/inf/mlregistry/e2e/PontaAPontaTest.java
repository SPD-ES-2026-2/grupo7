package br.ufg.inf.mlregistry.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import br.ufg.inf.mlregistry.api.ApiApplication;
import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida.DatasetDoEvento;
import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida.Dados;
import br.ufg.inf.mlregistry.comum.EventosJson;
import br.ufg.inf.mlregistry.comum.PapelDataset;
import br.ufg.inf.mlregistry.comum.TarefaML;
import br.ufg.inf.mlregistry.desktop.modelo.Promocao;
import br.ufg.inf.mlregistry.desktop.modelo.StatusPromocao;
import br.ufg.inf.mlregistry.desktop.promocao.ResultadoPromocao;
import br.ufg.inf.mlregistry.desktop.promocao.ResultadoReenvio;
import br.ufg.inf.mlregistry.integrador.EntradaDaFilaDeErros;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * O fluxo da promoção com as quatro partes de verdade: o desktop sem a tela sobre um SQLite novo, o
 * Redis e o MongoDB em contêineres, o integrador com a rota Camel e a API Spring Boot numa porta livre.
 * Cada teste usa um nome de modelo próprio, para a numeração das versões não depender da ordem.
 */
@Testcontainers
class PontaAPontaTest {

    @Container
    private static final MongoDBContainer MONGO = new MongoDBContainer("mongo:8.0");

    @Container
    private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7.4-alpine")
            .withExposedPorts(6379);

    private static final Duration PRAZO = Duration.ofSeconds(20);
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static ConfigurableApplicationContext api;
    private static URI enderecoDaApi;
    private static String redis;

    @TempDir
    private Path pasta;

    private Integrador integrador;
    private Desktop desktop;

    @BeforeAll
    static void subirApi() {
        redis = "redis://" + REDIS.getHost() + ":" + REDIS.getMappedPort(6379);
        api = new SpringApplicationBuilder(ApiApplication.class)
                .run("--spring.mongodb.uri=" + MONGO.getReplicaSetUrl("mlregistry"), "--server.port=0");
        enderecoDaApi = URI.create("http://localhost:" + api.getEnvironment().getProperty("local.server.port"));
    }

    @AfterAll
    static void descerApi() {
        api.close();
    }

    @BeforeEach
    void abrir() throws Exception {
        integrador = Integrador.iniciar(redis, enderecoDaApi);
        desktop = Desktop.abrir(pasta.resolve("mlregistry.db"), redis, enderecoDaApi);
    }

    @AfterEach
    void fechar() {
        desktop.close();
        if (integrador != null) {
            integrador.close();
        }
    }

    @Test
    void promocaoViraVersaoNoCatalogoEVoltaAoDesktop() throws Exception {
        Desktop.Treino treino = desktop.treinar(pasta, "xgboost");

        ResultadoPromocao resultado = desktop.promocao.promover(treino.execucaoId(), "churn-classifier",
                TarefaML.CLASSIFICACAO);

        assertThat(resultado.assinantes()).isEqualTo(1);
        Promocao promocao = esperarNoCatalogo(treino.execucaoId());
        assertThat(promocao.getStatus()).isEqualTo(StatusPromocao.ENVIADO);
        assertThat(promocao.getEstagioCatalogo()).isEqualTo("NENHUM");

        JsonNode versao = get("/versoes/" + promocao.getVersaoIdCatalogo());
        assertThat(versao.get("numero").asInt()).isEqualTo(1);
        assertThat(versao.get("estagio").asString()).isEqualTo("NENHUM");
        assertThat(versao.get("artefatoUri").asString()).isEqualTo("artefatos/churn/xgboost.joblib");
        assertThat(versao.get("metricasResumo").get("auc").asDouble()).isEqualTo(0.91);
        assertThat(versao.get("parametros").get("max_depth").asString()).isEqualTo("6");
        JsonNode origem = versao.get("origem");
        assertThat(origem.get("instalacaoId").asString()).isEqualTo(desktop.instalacaoId);
        assertThat(origem.get("execucaoId").asLong()).isEqualTo(treino.execucaoId());
        assertThat(origem.get("eventoId").asString()).isEqualTo(promocao.getEventoId());
        assertThat(hashes(versao.get("datasets"))).isEqualTo(treino.hashes());

        JsonNode modelos = get("/modelos?nome=churn-classifier");
        assertThat(modelos.size()).isEqualTo(1);
        assertThat(modelos.get(0).get("id").asString()).isEqualTo(versao.get("modeloId").asString());
        assertThat(modelos.get(0).get("tarefa").asString()).isEqualTo("CLASSIFICACAO");
    }

    @Test
    void mesmoEventoPublicadoDeNovoNaoCriaOutraVersao() throws Exception {
        Desktop.Treino treino = desktop.treinar(pasta, "lightgbm");
        desktop.promocao.promover(treino.execucaoId(), "churn-idempotente", TarefaML.CLASSIFICACAO);
        Promocao promocao = esperarNoCatalogo(treino.execucaoId());

        assertThat(desktop.publicar(promocao.getEventoJson())).isEqualTo(1);

        // No evento repetido o integrador devolve a versão que já existia: é o segundo retorno.
        await().atMost(PRAZO).until(desktop::retornosRecebidos, recebidos -> recebidos == 2);
        JsonNode versoes = get("/versoes?instalacaoId=" + codificado(desktop.instalacaoId));
        assertThat(versoes.size()).isEqualTo(1);
        assertThat(versoes.get(0).get("id").asString()).isEqualTo(promocao.getVersaoIdCatalogo());
        assertThat(desktop.promocaoDa(treino.execucaoId()).getVersaoIdCatalogo())
                .isEqualTo(promocao.getVersaoIdCatalogo());
    }

    @Test
    void promocaoComOIntegradorParadoFicaPendenteEEReenviadaQuandoEleVolta() throws Exception {
        integrador.close();
        integrador = null;
        Desktop.Treino treino = desktop.treinar(pasta, "random-forest");

        ResultadoPromocao resultado = desktop.promocao.promover(treino.execucaoId(), "churn-pendente",
                TarefaML.CLASSIFICACAO);

        assertThat(resultado.assinantes()).isZero();
        Promocao pendente = desktop.promocaoDa(treino.execucaoId());
        assertThat(pendente.getStatus()).isEqualTo(StatusPromocao.PENDENTE);

        integrador = Integrador.iniciar(redis, enderecoDaApi);
        ResultadoReenvio reenvio = desktop.promocao.reenviarPendentes();

        assertThat(reenvio.completo()).isTrue();
        assertThat(reenvio.enviadas()).isEqualTo(1);
        Promocao promocao = esperarNoCatalogo(treino.execucaoId());
        JsonNode versao = get("/versoes/" + promocao.getVersaoIdCatalogo());
        assertThat(versao.get("origem").get("eventoId").asString()).isEqualTo(pendente.getEventoId());
    }

    @Test
    void eventoQueAApiRecusaVaiParaAFilaDeErrosSemNovasTentativas() throws Exception {
        DatasetDoEvento semNome = new DatasetDoEvento(null, "1.0", "data/sem-nome.parquet", 10L, "a".repeat(64),
                PapelDataset.TREINO);
        EventoVersaoPromovida evento = EventoVersaoPromovida.novo(new Dados(desktop.instalacaoId, 99L, "churn",
                "baseline", "churn-recusado", TarefaML.CLASSIFICACAO, "artefatos/churn/recusado.joblib", Map.of(),
                Map.of(), List.of(semNome)), Clock.systemUTC());

        desktop.publicar(EventosJson.escrever(evento));

        EntradaDaFilaDeErros entrada = await().atMost(PRAZO)
                .until(integrador::maisAntigaNaFilaDeErros, Optional::isPresent)
                .orElseThrow();
        assertThat(entrada.eventoId()).isEqualTo(evento.eventoId());
        assertThat(entrada.tentativas()).isEqualTo(1);
        assertThat(entrada.erro()).contains("respondeu 400").contains("nome");
        assertThat(EventosJson.ler(entrada.mensagem())).isEqualTo(evento);
        assertThat(get("/modelos?nome=churn-recusado").size()).isZero();
    }

    @Test
    void estagioMudadoNaApiChegaAoDesktopPelaSincronizacao() throws Exception {
        Desktop.Treino treino = desktop.treinar(pasta, "catboost");
        desktop.promocao.promover(treino.execucaoId(), "churn-estagio", TarefaML.CLASSIFICACAO);
        Promocao promocao = esperarNoCatalogo(treino.execucaoId());

        HttpResponse<String> mudanca = HTTP.send(HttpRequest.newBuilder(
                        enderecoDaApi.resolve("/versoes/" + promocao.getVersaoIdCatalogo() + "/estagio"))
                .header("Content-Type", "application/json")
                .method("PATCH", HttpRequest.BodyPublishers.ofString("{\"estagio\":\"STAGING\"}"))
                .build(), HttpResponse.BodyHandlers.ofString());
        assertThat(mudanca.statusCode()).isEqualTo(200);

        assertThat(desktop.retorno.sincronizar()).isEqualTo(1);
        assertThat(desktop.promocaoDa(treino.execucaoId()).getEstagioCatalogo()).isEqualTo("STAGING");
        assertThat(desktop.retorno.sincronizar()).isZero();
    }

    private Promocao esperarNoCatalogo(long execucaoId) {
        return await().atMost(PRAZO)
                .until(() -> desktop.promocaoDa(execucaoId), p -> p.getVersaoIdCatalogo() != null);
    }

    private static JsonNode get(String caminho) throws Exception {
        HttpResponse<String> resposta = HTTP.send(HttpRequest.newBuilder(enderecoDaApi.resolve(caminho)).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(resposta.statusCode()).as("GET %s: %s", caminho, resposta.body()).isEqualTo(200);
        return JSON.readTree(resposta.body());
    }

    private static Set<String> hashes(JsonNode datasets) {
        Set<String> hashes = new HashSet<>();
        datasets.forEach(dataset -> hashes.add(dataset.get("hashSha256").asString()));
        return hashes;
    }

    private static String codificado(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }
}
