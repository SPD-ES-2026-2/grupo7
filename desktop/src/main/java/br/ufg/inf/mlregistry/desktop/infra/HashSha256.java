package br.ufg.inf.mlregistry.desktop.infra;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Calcula o hash SHA-256 de um arquivo de dataset. É esse valor que identifica o dataset no
 * catálogo, então ele vem sempre do conteúdo do arquivo, nunca digitado.
 */
public final class HashSha256 {

    private static final int TAMANHO_DO_BLOCO = 64 * 1024;

    private HashSha256() {
    }

    /**
     * Lê o arquivo em blocos, sem carregá-lo inteiro na memória.
     *
     * @return o hash em hexadecimal minúsculo, com 64 caracteres
     */
    public static String de(Path arquivo) throws IOException {
        MessageDigest sha256 = novoSha256();
        try (InputStream entrada = new DigestInputStream(Files.newInputStream(arquivo), sha256)) {
            byte[] bloco = new byte[TAMANHO_DO_BLOCO];
            while (entrada.read(bloco) != -1) {
                // O DigestInputStream atualiza o hash a cada leitura.
            }
        }
        return HexFormat.of().formatHex(sha256.digest());
    }

    private static MessageDigest novoSha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            // Toda JVM é obrigada a oferecer SHA-256.
            throw new IllegalStateException("SHA-256 indisponível nesta JVM", e);
        }
    }
}
