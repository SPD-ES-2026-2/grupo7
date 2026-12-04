package br.ufg.inf.mlregistry.desktop.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Os valores esperados são vetores de teste conhecidos do SHA-256.
 */
class HashSha256Test {

    @TempDir
    Path pasta;

    @Test
    void calculaOHashDoConteudoEmHexadecimalMinusculo() throws IOException {
        Path arquivo = Files.writeString(pasta.resolve("teste.txt"), "test", StandardCharsets.US_ASCII);

        assertThat(HashSha256.de(arquivo))
                .isEqualTo("9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08");
    }

    @Test
    void arquivoVazioTemOHashDaEntradaVazia() throws IOException {
        Path arquivo = Files.createFile(pasta.resolve("vazio.parquet"));

        assertThat(HashSha256.de(arquivo))
                .isEqualTo("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855");
    }

    @Test
    void arquivoMaiorQueOBufferELidoInteiro() throws IOException {
        byte[] umMilhaoDeA = new byte[1_000_000];
        Arrays.fill(umMilhaoDeA, (byte) 'a');
        Path arquivo = Files.write(pasta.resolve("grande.parquet"), umMilhaoDeA);

        assertThat(HashSha256.de(arquivo))
                .isEqualTo("cdc76e5c9914fb9281a1c7e284d73e67f1809a48a497200e046d39ccc7112cd0");
    }

    @Test
    void arquivoInexistenteLancaIOException() {
        assertThatThrownBy(() -> HashSha256.de(pasta.resolve("nao-existe.parquet")))
                .isInstanceOf(NoSuchFileException.class);
    }
}
