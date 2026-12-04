package br.ufg.inf.mlregistry.desktop.promocao;

import br.ufg.inf.mlregistry.comum.TarefaML;
import br.ufg.inf.mlregistry.desktop.modelo.Promocao;
import br.ufg.inf.mlregistry.desktop.modelo.StatusPromocao;
import br.ufg.inf.mlregistry.desktop.promocao.ResultadoPromocao.Entrega;
import br.ufg.inf.mlregistry.desktop.repositorio.PromocaoRepositorio;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Promove uma execução a versão de modelo: grava o evento em {@code promocao} e só depois o
 * publica. A promoção passa a ENVIADO apenas quando o PUBLISH informa que algum assinante recebeu
 * o evento. Se ninguém recebeu, ou se o Redis não respondeu, ela fica PENDENTE, com o evento
 * guardado para o reenvio da entrega final (seção 4.6).
 */
public class ServicoPromocao {

    private static final Logger LOG = Logger.getLogger(ServicoPromocao.class.getName());

    private final PromocaoRepositorio promocoes;
    private final PublicadorEventos publicador;

    public ServicoPromocao(PromocaoRepositorio promocoes, PublicadorEventos publicador) {
        this.promocoes = Objects.requireNonNull(promocoes, "promocoes");
        this.publicador = Objects.requireNonNull(publicador, "publicador");
    }

    /**
     * @throws br.ufg.inf.mlregistry.desktop.repositorio.RegistroInexistenteException se a execução não existir mais
     * @throws br.ufg.inf.mlregistry.desktop.repositorio.RegistroRepetidoException    se ela já tiver sido promovida
     */
    public ResultadoPromocao promover(Long execucaoId, String modeloNome, TarefaML tarefa) {
        Promocao promocao = promocoes.registrar(execucaoId, modeloNome, tarefa);
        long assinantes;
        try {
            assinantes = publicador.publicar(promocao.getEventoJson());
        } catch (PublicacaoFalhouException e) {
            LOG.log(Level.WARNING, "Evento " + promocao.getEventoId() + " não publicado: a promoção ficou PENDENTE", e);
            return new ResultadoPromocao(execucaoId, Entrega.REDIS_FORA_DO_AR, 0);
        }
        if (assinantes == 0) {
            return new ResultadoPromocao(execucaoId, Entrega.SEM_ASSINANTE, 0);
        }
        try {
            promocoes.marcarEnviada(promocao.getId());
        } catch (RuntimeException e) {
            // O evento já foi entregue. A falha não desfaz a promoção: só a deixa PENDENTE.
            LOG.log(Level.WARNING, "Evento " + promocao.getEventoId()
                    + " entregue, mas a promoção não foi marcada como ENVIADO", e);
            return new ResultadoPromocao(execucaoId, Entrega.ENTREGUE_SEM_REGISTRO, assinantes);
        }
        return new ResultadoPromocao(execucaoId, Entrega.ENTREGUE, assinantes);
    }

    /** Situação da promoção de cada execução promovida, pelo id da execução. */
    public Map<Long, StatusPromocao> situacaoPorExecucao() {
        return promocoes.situacaoPorExecucao();
    }
}
