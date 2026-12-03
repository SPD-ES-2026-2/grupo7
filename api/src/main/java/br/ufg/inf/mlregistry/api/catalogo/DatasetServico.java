package br.ufg.inf.mlregistry.api.catalogo;

import br.ufg.inf.mlregistry.api.erro.ConflitoException;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/**
 * Casos de uso dos datasets do catálogo.
 */
@Service
public class DatasetServico {

    private final DatasetRepositorio datasets;

    public DatasetServico(DatasetRepositorio datasets) {
        this.datasets = datasets;
    }

    /** Lista todos em ordem de nome e versão, ou só o de hash igual ao filtro. */
    public List<Dataset> listar(String hashSha256) {
        if (hashSha256 != null && !hashSha256.isBlank()) {
            return datasets.findByHashSha256(hashSha256).stream().toList();
        }
        return datasets.findAll(Sort.by("nome", "versao"));
    }

    public Dataset criar(DatasetRequisicao dados) {
        if (datasets.findByHashSha256(dados.hashSha256()).isPresent()) {
            throw new ConflitoException("Já existe um dataset com o hash " + dados.hashSha256() + ".");
        }
        if (datasets.existsByNomeAndVersao(dados.nome(), dados.versao())) {
            throw new ConflitoException("Já existe o dataset " + dados.nome() + " na versão " + dados.versao() + ".");
        }
        return datasets.save(Dataset.novo(dados.nome(), dados.versao(), dados.caminho(), dados.numLinhas(),
                dados.hashSha256()));
    }
}
