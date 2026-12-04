package br.ufg.inf.mlregistry.api.catalogo;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.ufg.inf.mlregistry.api.erro.ConflitoException;
import br.ufg.inf.mlregistry.api.erro.RecursoNaoEncontradoException;
import br.ufg.inf.mlregistry.comum.TarefaML;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Controlador de modelos com o serviço simulado.
 */
@WebMvcTest(ModeloControlador.class)
class ModeloControladorTest {

    private static final Modelo MODELO = new Modelo("m1", "churn", TarefaML.CLASSIFICACAO,
            "Prevê cancelamento", "retencao", 0, RelogioDeTeste.AGORA);
    private static final String CORPO = """
            {"nome": "churn", "tarefa": "CLASSIFICACAO", "descricao": "Prevê cancelamento", "projeto": "retencao"}
            """;

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private ModeloServico servico;

    @Test
    void listaModelosComFiltroPorNome() throws Exception {
        given(servico.listar("churn")).willReturn(List.of(MODELO));

        mvc.perform(get("/modelos").param("nome", "churn"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("m1"))
                .andExpect(jsonPath("$[0].criadoEm").value("2026-12-03T12:00:00Z"));
    }

    @Test
    void criaModeloERespondeCreatedComLocation() throws Exception {
        given(servico.criar(any())).willReturn(MODELO);

        mvc.perform(post("/modelos").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/modelos/m1")))
                .andExpect(jsonPath("$.nome").value("churn"));
        verify(servico).criar(new ModeloRequisicao("churn", TarefaML.CLASSIFICACAO, "Prevê cancelamento", "retencao"));
    }

    @Test
    void criarSemNomeDa400ApontandoOCampo() throws Exception {
        mvc.perform(post("/modelos").contentType(MediaType.APPLICATION_JSON).content("""
                        {"tarefa": "CLASSIFICACAO"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.campos.nome").exists());
        verifyNoInteractions(servico);
    }

    @Test
    void criarComTarefaDesconhecidaDa400() throws Exception {
        mvc.perform(post("/modelos").contentType(MediaType.APPLICATION_JSON).content("""
                        {"nome": "churn", "tarefa": "ADIVINHACAO"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        verifyNoInteractions(servico);
    }

    @Test
    void criarComNomeRepetidoDa409() throws Exception {
        given(servico.criar(any())).willThrow(new ConflitoException("Já existe um modelo com o nome churn."));

        mvc.perform(post("/modelos").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Já existe um modelo com o nome churn."));
    }

    @Test
    void buscaModelo() throws Exception {
        given(servico.buscar("m1")).willReturn(MODELO);

        mvc.perform(get("/modelos/m1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tarefa").value("CLASSIFICACAO"));
    }

    @Test
    void buscarModeloInexistenteDa404() throws Exception {
        given(servico.buscar("m9")).willThrow(new RecursoNaoEncontradoException("Modelo m9 não encontrado."));

        mvc.perform(get("/modelos/m9"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void alteraModelo() throws Exception {
        given(servico.atualizar(any(), any())).willReturn(MODELO);

        mvc.perform(put("/modelos/m1").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isOk());
        verify(servico).atualizar("m1",
                new ModeloRequisicao("churn", TarefaML.CLASSIFICACAO, "Prevê cancelamento", "retencao"));
    }

    @Test
    void removeModeloERespondeNoContent() throws Exception {
        mvc.perform(delete("/modelos/m1")).andExpect(status().isNoContent());

        verify(servico).remover("m1");
    }

    @Test
    void removerModeloInexistenteDa404() throws Exception {
        willThrow(new RecursoNaoEncontradoException("Modelo m9 não encontrado.")).given(servico).remover("m9");

        mvc.perform(delete("/modelos/m9")).andExpect(status().isNotFound());
    }
}
