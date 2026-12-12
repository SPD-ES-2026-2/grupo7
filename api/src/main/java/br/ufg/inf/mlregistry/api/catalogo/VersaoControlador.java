package br.ufg.inf.mlregistry.api.catalogo;

import br.ufg.inf.mlregistry.api.erro.ParametroInvalidoException;
import br.ufg.inf.mlregistry.comum.Estagio;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Endpoints de versões de modelo (seção 4.7).
 */
@RestController
@Tag(name = "Versões", description = "Versões de modelo e ciclo de estágio")
public class VersaoControlador {

    private final VersaoServico servico;

    public VersaoControlador(VersaoServico servico) {
        this.servico = servico;
    }

    @GetMapping("/modelos/{modeloId}/versoes")
    @Operation(summary = "Lista as versões de um modelo, com filtro opcional por estágio")
    @ApiResponse(responseCode = "200", description = "Versões em ordem de número")
    @ApiResponse(responseCode = "400", description = "Estágio desconhecido no filtro")
    @ApiResponse(responseCode = "404", description = "Modelo não encontrado")
    public List<Versao> listar(@PathVariable String modeloId, @RequestParam(required = false) Estagio estagio) {
        return servico.listar(modeloId, estagio);
    }

    @PostMapping("/modelos/{modeloId}/versoes")
    @Operation(summary = "Cria uma versão em NENHUM; a origem é opcional")
    @ApiResponse(responseCode = "201", description = "Versão criada")
    @ApiResponse(responseCode = "400", description = "Campos inválidos")
    @ApiResponse(responseCode = "404", description = "Modelo não encontrado ou dataset não cadastrado")
    @ApiResponse(responseCode = "409", description = "A execução de origem já virou versão")
    public ResponseEntity<Versao> criar(@PathVariable String modeloId,
            @Valid @RequestBody VersaoRequisicao requisicao) {
        Versao criada = servico.criar(modeloId, requisicao);
        URI local = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/versoes/{id}").buildAndExpand(criada.id()).toUri();
        return ResponseEntity.created(local).body(criada);
    }

    @GetMapping("/versoes")
    @Operation(summary = "Busca as versões pela origem: a instalação do desktop e, opcionalmente, a execução")
    @ApiResponse(responseCode = "200", description = "Versões em ordem de execução; lista vazia se não houver")
    @ApiResponse(responseCode = "400", description = "instalacaoId ausente ou em branco, ou execucaoId não numérico")
    public List<Versao> listarPorOrigem(@RequestParam String instalacaoId,
            @RequestParam(required = false) Long execucaoId) {
        if (instalacaoId.isBlank()) {
            throw new ParametroInvalidoException("Informe o instalacaoId da origem.");
        }
        return servico.porOrigem(instalacaoId, execucaoId);
    }

    @GetMapping("/versoes/{id}")
    @Operation(summary = "Consulta uma versão")
    @ApiResponse(responseCode = "200", description = "Versão encontrada")
    @ApiResponse(responseCode = "404", description = "Versão não encontrada")
    public Versao buscar(@PathVariable String id) {
        return servico.buscar(id);
    }

    @PatchMapping("/versoes/{id}/estagio")
    @Operation(summary = "Muda o estágio de uma versão")
    @ApiResponse(responseCode = "200", description = "Estágio alterado")
    @ApiResponse(responseCode = "400", description = "Estágio ausente ou desconhecido")
    @ApiResponse(responseCode = "404", description = "Versão não encontrada")
    @ApiResponse(responseCode = "409", description = "A versão foi alterada por outra requisição ao mesmo tempo")
    @ApiResponse(responseCode = "422", description = "Transição fora do ciclo de estágios")
    public Versao mudarEstagio(@PathVariable String id, @Valid @RequestBody MudancaDeEstagio mudanca) {
        return servico.mudarEstagio(id, mudanca.estagio());
    }
}
