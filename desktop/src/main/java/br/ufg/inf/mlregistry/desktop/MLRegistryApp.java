package br.ufg.inf.mlregistry.desktop;

import br.ufg.inf.mlregistry.desktop.controlador.ProjetoControlador;
import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.repositorio.InstalacaoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.ProjetoRepositorio;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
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

    @Override
    public void start(Stage palco) throws IOException {
        banco = BancoSqlite.abrir(arquivoDoBanco());
        Clock relogio = Clock.systemDefaultZone();
        // Garante o UUID desta instalação já na primeira abertura do banco.
        new InstalacaoRepositorio(banco, relogio).atual();
        ProjetoRepositorio projetos = new ProjetoRepositorio(banco);

        FXMLLoader carregador = new FXMLLoader(MLRegistryApp.class.getResource("/fxml/projetos.fxml"));
        carregador.setControllerFactory(tipo -> {
            if (tipo == ProjetoControlador.class) {
                return new ProjetoControlador(projetos, relogio);
            }
            throw new IllegalArgumentException("Controlador desconhecido: " + tipo.getName());
        });

        palco.setTitle("MLRegistry");
        palco.setScene(new Scene(carregador.load(), 760, 480));
        palco.show();
    }

    @Override
    public void stop() {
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
