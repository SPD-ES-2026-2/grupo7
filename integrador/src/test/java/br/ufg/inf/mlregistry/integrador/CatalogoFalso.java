package br.ufg.inf.mlregistry.integrador;

import br.ufg.inf.mlregistry.comum.Estagio;
import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida.DatasetDoEvento;
import br.ufg.inf.mlregistry.comum.TarefaML;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Catálogo em memória que segue as regras da API usadas pela rota: dataset não cadastrado na
 * versão dá 404, e a mesma origem não vira duas versões (409). Guarda as chamadas recebidas, e
 * cada teste pode programar falhas antes de uma operação.
 */
final class CatalogoFalso implements Catalogo {

    record Modelo(String id, String nome, TarefaML tarefa, String projeto) {
    }

    record Versao(String id, String modeloId, int numero, EventoVersaoPromovida evento) {
    }

    final Map<String, DatasetDoEvento> datasetsPorHash = new LinkedHashMap<>();
    final Map<String, Modelo> modelosPorNome = new LinkedHashMap<>();
    final List<Versao> versoes = new ArrayList<>();
    final List<String> chamadas = new ArrayList<>();
    private final Map<String, List<Supplier<RuntimeException>>> falhas = new LinkedHashMap<>();

    /** As próximas chamadas a {@code operacao} lançam, em ordem, as exceções informadas. */
    @SafeVarargs
    final void falharEm(String operacao, Supplier<RuntimeException>... excecoes) {
        falhas.computeIfAbsent(operacao, chave -> new ArrayList<>()).addAll(List.of(excecoes));
    }

    @Override
    public synchronized Optional<String> datasetPorHash(String hashSha256) {
        registrar("datasetPorHash");
        return datasetsPorHash.containsKey(hashSha256) ? Optional.of("d-" + hashSha256.substring(0, 6)) : Optional.empty();
    }

    @Override
    public synchronized String cadastrarDataset(DatasetDoEvento dataset) {
        registrar("cadastrarDataset");
        datasetsPorHash.put(dataset.hashSha256(), dataset);
        return "d-" + dataset.hashSha256().substring(0, 6);
    }

    @Override
    public synchronized Optional<String> modeloPorNome(String nome) {
        registrar("modeloPorNome");
        return Optional.ofNullable(modelosPorNome.get(nome)).map(Modelo::id);
    }

    @Override
    public synchronized String criarModelo(String nome, TarefaML tarefa, String projeto) {
        registrar("criarModelo");
        Modelo modelo = new Modelo("m" + (modelosPorNome.size() + 1), nome, tarefa, projeto);
        modelosPorNome.put(nome, modelo);
        return modelo.id();
    }

    @Override
    public synchronized VersaoRegistrada criarVersao(String modeloId, EventoVersaoPromovida evento) {
        registrar("criarVersao");
        for (DatasetDoEvento dataset : evento.dados().datasets()) {
            if (!datasetsPorHash.containsKey(dataset.hashSha256())) {
                throw new RespostaDeErroException("POST /modelos/" + modeloId + "/versoes", 404,
                        "Dataset com hash " + dataset.hashSha256() + " não está cadastrado.");
            }
        }
        EventoVersaoPromovida.Dados dados = evento.dados();
        boolean origemRepetida = versoes.stream().anyMatch(v -> v.evento().dados().instalacaoId()
                .equals(dados.instalacaoId()) && v.evento().dados().execucaoId() == dados.execucaoId());
        if (origemRepetida) {
            throw new RespostaDeErroException("POST /modelos/" + modeloId + "/versoes", 409,
                    "A execução " + dados.execucaoId() + " da instalação " + dados.instalacaoId()
                            + " já foi registrada como versão.");
        }
        int numero = (int) versoes.stream().filter(v -> v.modeloId().equals(modeloId)).count() + 1;
        Versao versao = new Versao("v" + (versoes.size() + 1), modeloId, numero, evento);
        versoes.add(versao);
        return new VersaoRegistrada(versao.id(), numero, Estagio.NENHUM);
    }

    @Override
    public synchronized Optional<VersaoRegistrada> versaoPorOrigem(String instalacaoId, long execucaoId) {
        registrar("versaoPorOrigem");
        return versoes.stream()
                .filter(v -> v.evento().dados().instalacaoId().equals(instalacaoId)
                        && v.evento().dados().execucaoId() == execucaoId)
                .findFirst()
                .map(v -> new VersaoRegistrada(v.id(), v.numero(), Estagio.NENHUM));
    }

    synchronized List<String> chamadas() {
        return List.copyOf(chamadas);
    }

    private void registrar(String operacao) {
        chamadas.add(operacao);
        List<Supplier<RuntimeException>> pendentes = falhas.get(operacao);
        if (pendentes != null && !pendentes.isEmpty()) {
            throw pendentes.removeFirst().get();
        }
    }
}
