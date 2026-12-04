package br.ufg.inf.mlregistry.api.catalogo;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints de datasets (seção 4.7).
 */
@RestController
@RequestMapping("/datasets")
@Tag(name = "Datasets", description = "Datasets usados no treino das versões")
public class DatasetControlador {

    private final DatasetServico servico;

    public DatasetControlador(DatasetServico servico) {
        this.servico = servico;
    }

    @GetMapping
    @Operation(summary = "Lista datasets, com filtro opcional por hash")
    public List<Dataset> listar(@RequestParam(required = false) String hashSha256) {
        return servico.listar(hashSha256);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastra um dataset")
    @ApiResponse(responseCode = "201", description = "Dataset cadastrado")
    @ApiResponse(responseCode = "400", description = "Campos inválidos")
    @ApiResponse(responseCode = "409", description = "Nome e versão ou hash já cadastrados")
    public Dataset criar(@Valid @RequestBody DatasetRequisicao requisicao) {
        return servico.criar(requisicao);
    }
}
