package br.ufg.inf.mlregistry.e2e;

import br.ufg.inf.mlregistry.comum.EventoVersaoRegistrada;
import br.ufg.inf.mlregistry.comum.EventosJson;
import br.ufg.inf.mlregistry.comum.PapelDataset;
import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.infra.HashSha256;
import br.ufg.inf.mlregistry.desktop.modelo.Dataset;
import br.ufg.inf.mlregistry.desktop.modelo.Experimento;
import br.ufg.inf.mlregistry.desktop.modelo.Projeto;
import br.ufg.inf.mlregistry.desktop.modelo.Promocao;
import br.ufg.inf.mlregistry.desktop.promocao.AssinanteRetorno;
import br.ufg.inf.mlregistry.desktop.promocao.ClienteCatalogo;
import br.ufg.inf.mlregistry.desktop.promocao.PublicadorRedis;
import br.ufg.inf.mlregistry.desktop.promocao.ServicoPromocao;
import br.ufg.inf.mlregistry.desktop.promocao.ServicoRetorno;
import br.ufg.inf.mlregistry.desktop.repositorio.DadosExecucao;
import br.ufg.inf.mlregistry.desktop.repositorio.DatasetRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.ExecucaoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.ExperimentoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.InstalacaoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.ProjetoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.PromocaoRepositorio;
import br.ufg.inf.mlregistry.desktop.repositorio.UsoDeDataset;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * O desktop sem a tela: as classes que o {@code MLRegistryApp} liga, sobre um SQLite novo. Conta os
 * retornos desta instalação que chegam pelo canal, para o teste saber quando o integrador terminou.
 */
final class Desktop implements AutoCloseable {

    /** Execução cadastrada e os hashes dos datasets que ela usou. */
    record Treino(long execucaoId, Set<String> hashes) {
    }

    final String instalacaoId;
    final ServicoPromocao promocao;
    final ServicoRetorno retorno;

    private final BancoSqlite banco;
    private final PromocaoRepositorio promocoes;
    private final PublicadorRedis publicador;
    private final AtomicInteger retornosRecebidos = new AtomicInteger();
    private final AssinanteRetorno assinante;
    private Long experimentoId;

    private Desktop(Path arquivo, String redis, URI api) {
        Clock relogio = Clock.systemDefaultZone();
        banco = BancoSqlite.abrir(arquivo);
        instalacaoId = new InstalacaoRepositorio(banco, relogio).atual().getId();
        promocoes = new PromocaoRepositorio(banco, instalacaoId, relogio);
        publicador = new PublicadorRedis(redis);
        promocao = new ServicoPromocao(promocoes, publicador);
        retorno = new ServicoRetorno(promocoes, instalacaoId, new ClienteCatalogo(api));
        assinante = AssinanteRetorno.assinar(redis, this::receber);
    }

    static Desktop abrir(Path arquivo, String redis, URI api) {
        return new Desktop(arquivo, redis, api);
    }

    /**
     * Cadastra dois datasets e uma execução concluída que os usa, como pela tela. Os arquivos têm
     * conteúdo único, para cada teste ter os próprios hashes.
     */
    Treino treinar(Path pasta, String algoritmo) throws IOException {
        Dataset clientes = dataset(pasta, "clientes", algoritmo, 10_000L);
        Dataset pedidos = dataset(pasta, "pedidos", algoritmo, null);
        long id = new ExecucaoRepositorio(banco).criar(new DadosExecucao(experimento(), algoritmo, "CONCLUIDA", null,
                null, "artefatos/churn/" + algoritmo + ".joblib", Map.of("max_depth", "6"), Map.of("auc", 0.91),
                List.of(new UsoDeDataset(clientes.getId(), PapelDataset.TREINO),
                        new UsoDeDataset(pedidos.getId(), PapelDataset.VALIDACAO)))).getId();
        return new Treino(id, Set.of(clientes.getHashSha256(), pedidos.getHashSha256()));
    }

    Promocao promocaoDa(long execucaoId) {
        return promocoes.listarTodos().stream()
                .filter(p -> p.getExecucao().getId() == execucaoId)
                .findFirst()
                .orElseThrow();
    }

    /** Publica um JSON qualquer no canal de eventos, como faria um reenvio. */
    long publicar(String json) {
        return publicador.publicar(json);
    }

    int retornosRecebidos() {
        return retornosRecebidos.get();
    }

    @Override
    public void close() {
        assinante.close();
        publicador.close();
        banco.close();
    }

    private void receber(String json) {
        EventoVersaoRegistrada evento = EventosJson.lerRetorno(json);
        retorno.aplicar(evento);
        if (instalacaoId.equals(evento.instalacaoId())) {
            retornosRecebidos.incrementAndGet();
        }
    }

    private Long experimento() {
        if (experimentoId == null) {
            Projeto projeto = new ProjetoRepositorio(banco).salvar(new Projeto("churn", null, LocalDateTime.now()));
            experimentoId = new ExperimentoRepositorio(banco).salvar(new Experimento(projeto, "baseline", null)).getId();
        }
        return experimentoId;
    }

    private Dataset dataset(Path pasta, String nome, String versao, Long linhas) throws IOException {
        Path arquivo = Files.writeString(pasta.resolve(nome + "_" + versao + ".parquet"),
                nome + " " + versao + " " + UUID.randomUUID());
        return new DatasetRepositorio(banco).salvar(
                new Dataset(nome, versao, arquivo.toString(), linhas, HashSha256.de(arquivo)));
    }
}
