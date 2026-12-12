package br.ufg.inf.mlregistry.api.catalogo;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.ufg.inf.mlregistry.api.erro.ConflitoException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Controlador de datasets com o serviço simulado.
 */
@WebMvcTest(DatasetControlador.class)
class DatasetControladorTest {

    private static final String HASH = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08";
    private static final Dataset DATASET = new Dataset("d1", "clientes", "2.1", "data/clientes.parquet", 10_000L, HASH);
    private static final String CORPO = """
            {"nome": "clientes", "versao": "2.1", "caminho": "data/clientes.parquet", "numLinhas": 10000,
             "hashSha256": "%s"}
            """.formatted(HASH);

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private DatasetServico servico;

    @Test
    void listaDatasetsPorHash() throws Exception {
        given(servico.listar(HASH)).willReturn(List.of(DATASET));

        mvc.perform(get("/datasets").param("hashSha256", HASH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nome").value("clientes"));
    }

    @Test
    void cadastraDataset() throws Exception {
        given(servico.criar(any())).willReturn(DATASET);

        mvc.perform(post("/datasets").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("d1"));
    }

    @Test
    void numeroDeLinhasNegativoDa400() throws Exception {
        mvc.perform(post("/datasets").contentType(MediaType.APPLICATION_JSON)
                        .content(CORPO.replace("10000", "-1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.numLinhas").exists());
        verifyNoInteractions(servico);
    }

    @Test
    void numeroDeLinhasAusenteEAceito() throws Exception {
        given(servico.criar(any())).willReturn(DATASET);

        mvc.perform(post("/datasets").contentType(MediaType.APPLICATION_JSON)
                        .content(CORPO.replace("\"numLinhas\": 10000,", "")))
                .andExpect(status().isCreated());
        verify(servico).criar(argThat(requisicao -> requisicao.numLinhas() == null));
    }

    @Test
    void jsonQuebradoDa400() throws Exception {
        mvc.perform(post("/datasets").contentType(MediaType.APPLICATION_JSON).content("{\"nome\": "))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(servico);
    }

    @Test
    void hashRepetidoDa409() throws Exception {
        given(servico.criar(any())).willThrow(new ConflitoException("Já existe um dataset com o hash " + HASH + "."));

        mvc.perform(post("/datasets").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isConflict());
    }

    @Test
    void cadastroSimultaneoBarradoPeloIndiceDa409() throws Exception {
        given(servico.criar(any())).willThrow(new DuplicateKeyException("uk_datasets_hash"));

        mvc.perform(post("/datasets").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").exists());
    }
}
