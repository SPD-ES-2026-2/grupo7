package br.ufg.inf.mlregistry.api.catalogo;

import java.util.Objects;

/**
 * Execução do desktop que deu origem a uma versão. O par {@code (instalacaoId, execucaoId)} é
 * único no catálogo; {@code eventoId} registra o evento que trouxe a versão.
 */
public record Origem(String instalacaoId, Long execucaoId, String eventoId) {

    public Origem {
        Objects.requireNonNull(instalacaoId, "instalacaoId");
        Objects.requireNonNull(execucaoId, "execucaoId");
    }
}
