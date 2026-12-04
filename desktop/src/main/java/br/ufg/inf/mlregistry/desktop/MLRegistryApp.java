package br.ufg.inf.mlregistry.desktop;

import br.ufg.inf.mlregistry.desktop.controlador.DatasetControlador;
import br.ufg.inf.mlregistry.desktop.controlador.ExecucaoControlador;
import br.ufg.inf.mlregistry.desktop.controlador.ExperimentoControlador;
import br.ufg.inf.mlregistry.desktop.controlador.PrincipalControlador;
import br.ufg.inf.mlregistry.desktop.controlador.ProjetoControlador;
import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.repositorio.DatasetRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.ExecucaoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.ExperimentoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.InstalacaoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.ProjetoRepositorio;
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
 * {@code ~/.mlregistry/mlregistry.db}.
 */
public class MLRegistryApp extends Application {

    private BancoSqlite banco;
    private ExecutorService calculos;

    @Override
    public void start(Stage palco) throws IOException {
        banco = BancoSqlite.abrir(arquivoDoBanco());
        Clock relogio = Clock.systemDefaultZone();
        // Garante o UUID desta instalação já na primeira abertura do banco.
        new InstalacaoRepositorio(banco, relogio).atual();
        ProjetoRepositorio projetos = new ProjetoRepositorio(banco);
        ExperimentoRepositorio experimentos = new ExperimentoRepositorio(banco);
        DatasetRepositorio datasets = new DatasetRepositorio(banco);
        // O hash de arquivos grandes é calculado numa thread à parte, para a tela não travar.
        calculos = Executors.newSingleThreadExecutor(tarefa -> {
            Thread thread = new Thread(tarefa, "calculo-de-hash");
            thread.setDaemon(true);
            return thread;
        });
        Map<Class<?>, Object> controladores = Map.of(
                PrincipalControlador.class, new PrincipalControlador(),
                ProjetoControlador.class, new ProjetoControlador(projetos, relogio),
                ExperimentoControlador.class, new ExperimentoControlador(experimentos, projetos),
                ExecucaoControlador.class,
                new ExecucaoControlador(new ExecucaoRepositorio(banco), experimentos, datasets),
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
    }

    @Override
    public void stop() {
        if (calculos != null) {
            calculos.shutdownNow();
        }
        if (banco != null) {
            banco.close();
        }
    }

    static Path arquivoDoBanco() {
        String configurado = System.getProperty("mlregistry.db");
        if (configurado != null && !configurado.isBlank()) {
            return Path.of(configurado);
        }
        return Path.of(System.getProperty("user.home"), ".mlregistry", "mlregistry.db");
    }
}
