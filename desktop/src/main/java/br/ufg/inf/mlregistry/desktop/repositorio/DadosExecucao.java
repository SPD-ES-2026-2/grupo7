package br.ufg.inf.mlregistry.desktop.repositorio;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Tudo o que o formulário de execução grava de uma vez: os campos da execução, os parâmetros, as
 * métricas e os datasets usados. Os mapas guardam a ordem em que os itens foram digitados, e um
 * dataset repetido no mesmo papel conta uma vez só.
 *
 * @param inicio pode ser nulo
 * @param fim    pode ser nulo
 */
public record DadosExecucao(
        Long experimentoId,
        String algoritmo,
        String status,
        LocalDateTime inicio,
        LocalDateTime fim,
        String artefatoUri,
        Map<String, String> parametros,
        Map<String, Double> metricas,
        List<UsoDeDataset> datasets) {

    public DadosExecucao {
        Objects.requireNonNull(experimentoId, "experimentoId");
        Objects.requireNonNull(algoritmo, "algoritmo");
        Objects.requireNonNull(status, "status");
        parametros = Collections.unmodifiableMap(new LinkedHashMap<>(parametros));
        metricas = Collections.unmodifiableMap(new LinkedHashMap<>(metricas));
        datasets = List.copyOf(new LinkedHashSet<>(datasets));
    }
}
