package br.ufg.inf.mlregistry.desktop.repositorio;

import br.ufg.inf.mlregistry.desktop.infra.BancoSqlite;
import br.ufg.inf.mlregistry.desktop.modelo.Instalacao;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entrega a instalação deste desktop, criando-a com um UUID novo na primeira vez.
 */
public class InstalacaoRepositorio {

    private final BancoSqlite banco;
    private final Clock relogio;

    public InstalacaoRepositorio(BancoSqlite banco, Clock relogio) {
        this.banco = banco;
        this.relogio = relogio;
    }

    /**
     * Devolve a instalação gravada, criando-a se ainda não existir. O app chama este método uma
     * vez, ao abrir o banco. Se dois processos abrirem o mesmo arquivo pela primeira vez ao mesmo
     * tempo e cada um gravar uma linha, as leituras seguintes ficam sempre com a mais antiga.
     */
    public Instalacao atual() {
        return banco.emTransacao(em -> em
                .createQuery("select i from Instalacao i order by i.criadaEm, i.id", Instalacao.class)
                .setMaxResults(1)
                .getResultStream()
                .findFirst()
                .orElseGet(() -> {
                    Instalacao nova = new Instalacao(UUID.randomUUID().toString(), LocalDateTime.now(relogio));
                    em.persist(nova);
                    return nova;
                }));
    }
}
