package br.ufg.inf.mlregistry.desktop.promocao;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.ufg.inf.mlregistry.comum.Estagio;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Cliente da API contra um servidor HTTP local do próprio JDK.
 */
class ClienteCatalogoTest {

    private final List<String> alvos = new CopyOnWriteArrayList<>();
    private volatile int status = 200;
    private volatile String corpo = "[]";
    private HttpServer servidor;
    private ClienteCatalogo cliente;

    @BeforeEach
    void subirServidor() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        servidor.createContext("/", troca -> {
            alvos.add(troca.getRequestURI().getRawPath() + "?" + troca.getRequestURI().getRawQuery());
            byte[] bytes = corpo.getBytes(UTF_8);
            troca.sendResponseHeaders(status, bytes.length);
            try (OutputStream saida = troca.getResponseBody()) {
                saida.write(bytes);
            }
        });
        servidor.start();
        cliente = new ClienteCatalogo(URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/"));
    }

    @AfterEach
    void pararServidor() {
        servidor.stop(0);
    }

    @Test
    void leAsVersoesDaInstalacao() {
        corpo = """
                [{"id":"v1","modeloId":"m1","numero":1,"estagio":"NENHUM",
                  "origem":{"instalacaoId":"instalação a","execucaoId":7,"eventoId":"e7"}},
                 {"id":"v2","modeloId":"m1","numero":2,"estagio":"STAGING",
                  "origem":{"instalacaoId":"instalação a","execucaoId":42,"eventoId":"e42"}}]
                """;

        assertThat(cliente.daInstalacao("instalação a")).containsExactly(
                new VersaoNoCatalogo("v1", 7, 1, Estagio.NENHUM), new VersaoNoCatalogo("v2", 42, 2, Estagio.STAGING));
        assertThat(alvos).containsExactly("/versoes?instalacaoId=instala%C3%A7%C3%A3o+a");
    }

    @Test
    void respostaDeErroViraCatalogoIndisponivel() {
        status = 500;
        corpo = "{\"detail\":\"erro\"}";

        assertThatThrownBy(() -> cliente.daInstalacao("a")).isInstanceOf(CatalogoIndisponivelException.class)
                .hasMessageEndingWith("respondeu 500");
    }

    @Test
    void respostaQueNaoEAListaViraCatalogoIndisponivel() {
        corpo = "[{\"id\":\"v1\"}]";

        assertThatThrownBy(() -> cliente.daInstalacao("a")).isInstanceOf(CatalogoIndisponivelException.class)
                .hasMessageEndingWith("não é a lista de versões esperada");
    }

    @Test
    void apiForaDoArViraCatalogoIndisponivel() throws IOException {
        int portaLivre;
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            portaLivre = socket.getLocalPort();
        }
        ClienteCatalogo semApi = new ClienteCatalogo(URI.create("http://127.0.0.1:" + portaLivre));

        assertThatThrownBy(() -> semApi.daInstalacao("a")).isInstanceOf(CatalogoIndisponivelException.class)
                .hasMessage("A API em http://127.0.0.1:" + portaLivre + " não respondeu");
    }
}
