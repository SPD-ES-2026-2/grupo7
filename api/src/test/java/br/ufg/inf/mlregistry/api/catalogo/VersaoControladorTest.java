package br.ufg.inf.mlregistry.api.catalogo;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.ufg.inf.mlregistry.api.erro.ConflitoException;
import br.ufg.inf.mlregistry.api.erro.RecursoNaoEncontradoException;
import br.ufg.inf.mlregistry.api.erro.TransicaoInvalidaException;
import br.ufg.inf.mlregistry.comum.Estagio;
import br.ufg.inf.mlregistry.comum.PapelDataset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Controlador de versões com o serviço simulado.
 */
@WebMvcTest(VersaoControlador.class)
class VersaoControladorTest {

    private static final String HASH = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08";
    private static final Versao VERSAO = new Versao("v1", "m1", 1, Estagio.NENHUM, "artefatos/churn.joblib",
            Map.of("auc", 0.91), Map.of(), List.of(), new Origem("instalacao-a", 42L, "evento-1"),
            RelogioDeTeste.AGORA, 0L);
    private static final String CORPO = """
            {
              "artefatoUri": "artefatos/churn.joblib",
              "metricasResumo": {"auc": 0.91},
              "datasets": [{"hashSha256": "%s", "papel": "TREINO"}],
              "origem": {"instalacaoId": "instalacao-a", "execucaoId": 42, "eventoId": "evento-1"}
            }
            """.formatted(HASH);

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private VersaoServico servico;

    @Test
    void listaVersoesDoModeloPorEstagio() throws Exception {
        given(servico.listar("m1", Estagio.STAGING)).willReturn(List.of(VERSAO));

        mvc.perform(get("/modelos/m1/versoes").param("estagio", "STAGING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].numero").value(1));
    }

    @Test
    void estagioDesconhecidoNoFiltroDa400() throws Exception {
        mvc.perform(get("/modelos/m1/versoes").param("estagio", "TESTANDO"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("O parâmetro estagio não aceita o valor TESTANDO."));
        verifyNoInteractions(servico);
    }

    @Test
    void listarVersoesDeModeloInexistenteDa404() throws Exception {
        given(servico.listar("m9", null)).willThrow(new RecursoNaoEncontradoException("Modelo m9 não encontrado."));

        mvc.perform(get("/modelos/m9/versoes")).andExpect(status().isNotFound());
    }

    @Test
    void criaVersaoERespondeCreatedComLocationDaVersao() throws Exception {
        given(servico.criar(eq("m1"), any())).willReturn(VERSAO);

        mvc.perform(post("/modelos/m1/versoes").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/versoes/v1")))
                .andExpect(jsonPath("$.estagio").value("NENHUM"));
        verify(servico).criar("m1", new VersaoRequisicao("artefatos/churn.joblib", Map.of("auc", 0.91), null,
                List.of(new DatasetUsado(HASH, PapelDataset.TREINO)),
                new OrigemRequisicao("instalacao-a", 42L, "evento-1")));
    }

    @Test
    void hashMalFormadoDa400ApontandoODataset() throws Exception {
        mvc.perform(post("/modelos/m1/versoes").contentType(MediaType.APPLICATION_JSON)
                        .content(CORPO.replace(HASH, "ABC")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos['datasets[0].hashSha256']").exists());
        verifyNoInteractions(servico);
    }

    @Test
    void origemSemExecucaoDa400() throws Exception {
        mvc.perform(post("/modelos/m1/versoes").contentType(MediaType.APPLICATION_JSON)
                        .content(CORPO.replace("\"execucaoId\": 42, ", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos['origem.execucaoId']").exists());
    }

    @Test
    void origemJaRegistradaDa409() throws Exception {
        given(servico.criar(eq("m1"), any())).willThrow(new ConflitoException("A execução 42 já foi registrada."));

        mvc.perform(post("/modelos/m1/versoes").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isConflict());
    }

    @Test
    void buscaVersoesPelaOrigem() throws Exception {
        given(servico.porOrigem("instalacao-a", 42L)).willReturn(List.of(VERSAO));

        mvc.perform(get("/versoes").param("instalacaoId", "instalacao-a").param("execucaoId", "42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("v1"))
                .andExpect(jsonPath("$[0].origem.execucaoId").value(42));
    }

    @Test
    void buscaTodasAsVersoesDaInstalacao() throws Exception {
        given(servico.porOrigem("instalacao-a", null)).willReturn(List.of(VERSAO));

        mvc.perform(get("/versoes").param("instalacaoId", "instalacao-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void buscaPelaOrigemSemInstalacaoDa400() throws Exception {
        mvc.perform(get("/versoes").param("execucaoId", "42"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Informe o parâmetro instalacaoId."));
    }

    @Test
    void buscaPelaOrigemComInstalacaoEmBrancoDa400() throws Exception {
        mvc.perform(get("/versoes").param("instalacaoId", " "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Informe o instalacaoId da origem."));
    }

    @Test
    void buscaPelaOrigemComExecucaoNaoNumericaDa400() throws Exception {
        mvc.perform(get("/versoes").param("instalacaoId", "instalacao-a").param("execucaoId", "quarenta"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void buscaVersao() throws Exception {
        given(servico.buscar("v1")).willReturn(VERSAO);

        mvc.perform(get("/versoes/v1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.origem.execucaoId").value(42));
    }

    @Test
    void buscarVersaoInexistenteDa404() throws Exception {
        given(servico.buscar("v9")).willThrow(new RecursoNaoEncontradoException("Versão v9 não encontrada."));

        mvc.perform(get("/versoes/v9")).andExpect(status().isNotFound());
    }

    @Test
    void mudaEstagio() throws Exception {
        given(servico.mudarEstagio("v1", Estagio.STAGING)).willReturn(VERSAO.withEstagio(Estagio.STAGING));

        mvc.perform(patch("/versoes/v1/estagio").contentType(MediaType.APPLICATION_JSON).content("""
                        {"estagio": "STAGING"}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estagio").value("STAGING"));
    }

    @Test
    void transicaoInvalidaDa422() throws Exception {
        given(servico.mudarEstagio("v1", Estagio.PRODUCTION))
                .willThrow(new TransicaoInvalidaException(Estagio.NENHUM, Estagio.PRODUCTION));

        mvc.perform(patch("/versoes/v1/estagio").contentType(MediaType.APPLICATION_JSON).content("""
                        {"estagio": "PRODUCTION"}
                        """))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void mudancaSemEstagioDa400() throws Exception {
        mvc.perform(patch("/versoes/v1/estagio").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.estagio").exists());
    }

    @Test
    void alteracaoConcorrenteDaMesmaVersaoDa409() throws Exception {
        given(servico.mudarEstagio("v1", Estagio.STAGING)).willThrow(new OptimisticLockingFailureException("revisão"));

        mvc.perform(patch("/versoes/v1/estagio").contentType(MediaType.APPLICATION_JSON).content("""
                        {"estagio": "STAGING"}
                        """))
                .andExpect(status().isConflict());
    }
}
