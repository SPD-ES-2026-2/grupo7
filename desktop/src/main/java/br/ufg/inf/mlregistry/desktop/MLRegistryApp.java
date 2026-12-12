package br.ufg.inf.mlregistry.desktop;

import br.ufg.inf.mlregistry.desktop.controlador.DatasetControlador;
import br.ufg.inf.mlregistry.desktop.controlador.ExecucaoControlador;
import br.ufg.inf.mlregistry.desktop.controlador.ExperimentoControlador;
import br.ufg.inf.mlregistry.desktop.controlador.PrincipalControlador;
import br.ufg.inf.mlregistry.desktop.controlador.ProjetoControlador;
import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.promocao.PublicadorRedis;
import br.ufg.inf.mlregistry.desktop.promocao.ServicoPromocao;
import br.ufg.inf.mlregistry.desktop.repositorio.DatasetRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.ExecucaoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.ExperimentoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.InstalacaoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.ProjetoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.PromocaoRepositorio;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Aplicativo desktop do MLRegistry.
 *
 * <p>O arquivo do banco vem da propriedade {@code mlregistry.db}; sem ela, fica em
 * {@code ~/.mlregistry/mlregistry.db}. O endereço do Redis vem de {@code mlregistry.redis}; sem
 * ela, é {@code redis://localhost:6379}, o do {@code docker-compose.yml}.
 */
public class MLRegistryApp extends Application {

    private static final String REDIS_PADRAO = "redis://localhost:6379";

    private BancoSqlite banco;
    private ExecutorService calculos;
    private ExecutorService envios;
    private PublicadorRedis publicador;

    @Override
    public void start(Stage palco) throws IOException {
        banco = BancoSqlite.abrir(arquivoDoBanco());
        Clock relogio = Clock.systemDefaultZone();
        // Garante o UUID desta instalação já na primeira abertura do banco. Ele vai em todo evento.
        String instalacaoId = new InstalacaoRepositorio(banco, relogio).atual().getId();
        ProjetoRepositorio projetos = new ProjetoRepositorio(banco);
        ExperimentoRepositorio experimentos = new ExperimentoRepositorio(banco);
        DatasetRepositorio datasets = new DatasetRepositorio(banco);
        // O hash de arquivos grandes e a publicação no Redis rodam em threads à parte, para a tela não travar.
        calculos = umaThread("calculo-de-hash");
        envios = umaThread("publicacao-de-eventos");
        publicador = new PublicadorRedis(enderecoDoRedis());
        ServicoPromocao promocao = new ServicoPromocao(new PromocaoRepositorio(banco, instalacaoId, relogio),
                publicador);
        ExecucaoControlador execucoes =
                new ExecucaoControlador(new ExecucaoRepositorio(banco), experimentos, datasets, promocao, envios);
        Map<Class<?>, Object> controladores = Map.of(
                PrincipalControlador.class, new PrincipalControlador(),
                ProjetoControlador.class, new ProjetoControlador(projetos, relogio),
                ExperimentoControlador.class, new ExperimentoControlador(experimentos, projetos),
                ExecucaoControlador.class, execucoes,
                DatasetControlador.class, new DatasetControlador(datasets, calculos));

        FXMLLoader carregador = new FXMLLoader(MLRegistryApp.class.getResource("/fxml/principal.fxml"));
        carregador.setControllerFactory(tipo -> {
            Object controlador = controladores.get(tipo);
            if (controlador == null) {
                throw new IllegalArgumentException("Controlador desconhecido: " + tipo.getName());
            }
            return controlador;
        });

        palco.setTitle("MLRegistry");
        palco.setScene(new Scene(carregador.load(), 1180, 760));
        palco.setMinWidth(900);
        palco.setMinHeight(600);
        palco.show();
        // Publica de novo o que ficou pendente da última vez, como o integrador fora do ar.
        execucoes.reenviarPendentesAoAbrir();
    }

    @Override
    public void stop() {
        if (calculos != null) {
            calculos.shutdownNow();
        }
        if (envios != null) {
            envios.shutdownNow();
        }
        if (publicador != null) {
            publicador.close();
        }
        if (banco != null) {
            banco.close();
        }
    }

    private static ExecutorService umaThread(String nome) {
        return Executors.newSingleThreadExecutor(tarefa -> {
            Thread thread = new Thread(tarefa, nome);
            thread.setDaemon(true);
            return thread;
        });
    }

    static String enderecoDoRedis() {
        String configurado = System.getProperty("mlregistry.redis");
        return configurado == null || configurado.isBlank() ? REDIS_PADRAO : configurado;
    }

    static Path arquivoDoBanco() {
        String configurado = System.getProperty("mlregistry.db");
        if (configurado != null && !configurado.isBlank()) {
            return Path.of(configurado);
        }
        return Path.of(System.getProperty("user.home"), ".mlregistry", "mlregistry.db");
    }
}
