package br.ufg.inf.mlregistry.desktop.promocao;

import br.ufg.inf.mlregistry.comum.Estagio;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cliente HTTP da API de catálogo, só com a consulta de que o desktop precisa:
 * {@code GET /versoes?instalacaoId=}. As esperas são curtas, como as do Redis, porque a consulta
 * roda quando o desktop abre.
 */
public final class ClienteCatalogo implements CatalogoDeVersoes {

    private static final Duration ESPERA_PELA_CONEXAO = Duration.ofSeconds(2);
    private static final Duration ESPERA_PELA_RESPOSTA = Duration.ofSeconds(3);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final String base;
    private final HttpClient http;

    /**
     * @param base endereço da API, como {@code http://localhost:8080}
     */
    public ClienteCatalogo(URI base) {
        this.base = base.toString().replaceAll("/+$", "");
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(ESPERA_PELA_CONEXAO)
                .build();
    }

    @Override
    public List<VersaoNoCatalogo> daInstalacao(String instalacaoId) {
        String caminho = "/versoes?instalacaoId=" + URLEncoder.encode(instalacaoId, StandardCharsets.UTF_8);
        HttpRequest requisicao = HttpRequest.newBuilder(URI.create(base + caminho))
                .timeout(ESPERA_PELA_RESPOSTA)
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<String> resposta;
        try {
            resposta = http.send(requisicao, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new CatalogoIndisponivelException("A API em " + base + " não respondeu", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CatalogoIndisponivelException("A consulta à API em " + base + " foi interrompida", e);
        }
        if (resposta.statusCode() != 200) {
            throw new CatalogoIndisponivelException("A API em " + base + " respondeu " + resposta.statusCode(), null);
        }
        try {
            List<VersaoNoCatalogo> versoes = new ArrayList<>();
            for (JsonNode versao : JSON.readTree(resposta.body())) {
                versoes.add(new VersaoNoCatalogo(versao.get("id").asString(),
                        versao.get("origem").get("execucaoId").asLong(), versao.get("numero").asInt(),
                        Estagio.valueOf(versao.get("estagio").asString())));
            }
            return List.copyOf(versoes);
        } catch (RuntimeException e) {
            // JSON inválido, campo ausente ou estágio desconhecido.
            throw new CatalogoIndisponivelException("A resposta da API em " + base + " não é a lista de versões "
                    + "esperada", e);
        }
    }
}
