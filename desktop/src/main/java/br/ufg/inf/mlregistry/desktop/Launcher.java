package br.ufg.inf.mlregistry.desktop;

import javafx.application.Application;

/**
 * Ponto de entrada separado da classe {@link Application}, para o JavaFX rodar pelo classpath
 * sem {@code module-info}.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        Application.launch(MLRegistryApp.class, args);
    }
}
