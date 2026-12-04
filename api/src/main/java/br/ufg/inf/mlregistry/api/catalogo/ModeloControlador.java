package br.ufg.inf.mlregistry.api.catalogo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Endpoints de modelos (seção 4.7).
 */
@RestController
@RequestMapping("/modelos")
@Tag(name = "Modelos", description = "Modelos do catálogo")
public class ModeloControlador {

    private final ModeloServico servico;

    public ModeloControlador(ModeloServico servico) {
        this.servico = servico;
    }

    @GetMapping
    @Operation(summary = "Lista modelos, com filtro opcional por nome")
    public List<Modelo> listar(@RequestParam(required = false) String nome) {
        return servico.listar(nome);
    }

    @PostMapping
    @Operation(summary = "Cria um modelo")
    @ApiResponse(responseCode = "201", description = "Modelo criado")
    @ApiResponse(responseCode = "400", description = "Campos inválidos")
    @ApiResponse(responseCode = "409", description = "Já existe um modelo com esse nome")
    public ResponseEntity<Modelo> criar(@Valid @RequestBody ModeloRequisicao requisicao) {
        Modelo criado = servico.criar(requisicao);
        URI local = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(criado.id()).toUri();
        return ResponseEntity.created(local).body(criado);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta um modelo")
    @ApiResponse(responseCode = "200", description = "Modelo encontrado")
    @ApiResponse(responseCode = "404", description = "Modelo não encontrado")
    public Modelo buscar(@PathVariable String id) {
        return servico.buscar(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Altera nome, tarefa, descrição e projeto de um modelo")
    @ApiResponse(responseCode = "200", description = "Modelo alterado")
    @ApiResponse(responseCode = "400", description = "Campos inválidos")
    @ApiResponse(responseCode = "404", description = "Modelo não encontrado")
    @ApiResponse(responseCode = "409", description = "Já existe outro modelo com esse nome")
    public Modelo atualizar(@PathVariable String id, @Valid @RequestBody ModeloRequisicao requisicao) {
        return servico.atualizar(id, requisicao);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Remove um modelo e todas as suas versões")
    @ApiResponse(responseCode = "204", description = "Modelo removido")
    @ApiResponse(responseCode = "404", description = "Modelo não encontrado")
    public ResponseEntity<Void> remover(@PathVariable String id) {
        servico.remover(id);
        return ResponseEntity.noContent().build();
    }
}
