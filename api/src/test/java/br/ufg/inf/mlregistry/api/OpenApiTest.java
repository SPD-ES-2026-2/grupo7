package br.ufg.inf.mlregistry.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Confere o contrato exportado em docs/openapi.yaml com o que o Springdoc gera dos controladores.
 * Depois de mudar a API, regrave o arquivo com
 * {@code mvn -pl api test -Dtest=OpenApiTest -Dopenapi.atualizar=true}.
 */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiTest {

    private static final Path EXPORTADO = Path.of("..", "docs", "openapi.yaml");

    @Autowired
    private MockMvc mvc;

    @Test
    void openapiExportadoEIgualAoQueAApiGera() throws Exception {
        String gerado = mvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        if (Boolean.getBoolean("openapi.atualizar")) {
            Files.writeString(EXPORTADO, gerado, StandardCharsets.UTF_8);
        }

        assertThat(Files.readString(EXPORTADO, StandardCharsets.UTF_8))
                .as("docs/openapi.yaml está desatualizado; regrave com "
                        + "mvn -pl api test -Dtest=OpenApiTest -Dopenapi.atualizar=true")
                .isEqualTo(gerado);
    }
}
