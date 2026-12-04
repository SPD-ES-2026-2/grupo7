package br.ufg.inf.mlregistry.desktop.repositorio;

import java.sql.SQLException;

/**
 * Reconhece, na cadeia de causas de uma exceção, qual restrição do SQLite foi violada. As
 * mensagens procuradas são as do próprio SQLite ("UNIQUE constraint failed" e
 * "FOREIGN KEY constraint failed").
 */
final class ViolacaoDeRestricao {

    private ViolacaoDeRestricao() {
    }

    static boolean unicidade(Throwable erro) {
        return mensagemContem(erro, "UNIQUE constraint failed");
    }

    static boolean chaveEstrangeira(Throwable erro) {
        return mensagemContem(erro, "FOREIGN KEY constraint failed");
    }

    private static boolean mensagemContem(Throwable erro, String trecho) {
        for (Throwable causa = erro; causa != null; causa = causa.getCause()) {
            if (causa instanceof SQLException sql && sql.getMessage() != null && sql.getMessage().contains(trecho)) {
                return true;
            }
        }
        return false;
    }
}
