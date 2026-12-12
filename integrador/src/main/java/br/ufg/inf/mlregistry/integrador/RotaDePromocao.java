package br.ufg.inf.mlregistry.integrador;

import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida.DatasetDoEvento;
import java.util.Objects;
import org.apache.camel.Exchange;
import org.apache.camel.LoggingLevel;
import org.apache.camel.builder.RouteBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Rota Apache Camel que registra no catálogo cada execução promovida no desktop (seção 4.6).
 *
 * <p>O assinante do Redis entrega o JSON do evento em {@link #ENTRADA}, uma fila em memória que
 * separa a thread do Lettuce do processamento. A rota confere o evento, garante cada dataset pelo
 * hash, garante o modelo pelo nome e cria a versão com a origem. Todos os passos podem ser
 * repetidos sem efeito duplicado: os dois primeiros consultam antes de cadastrar, e a origem
 * {@code (instalacaoId, execucaoId)} é única no catálogo. Um evento que chega de novo recebe 409
 * na criação da versão e é tratado como já processado (F2), e não como erro.
 */
public final class RotaDePromocao extends RouteBuilder {

    /** Endpoint em que o assinante do Redis entrega as mensagens. */
    public static final String ENTRADA = "seda:eventos";
    static final String ID_DA_ROTA = "promocao";
    /** Propriedade da troca que marca o evento cuja versão já existia no catálogo. */
    static final String JA_PROCESSADO = "jaProcessado";

    private static final Logger LOG = LoggerFactory.getLogger(RotaDePromocao.class);
    private static final String EVENTO = "evento";
    private static final String EVENTO_ID = "eventoId";
    private static final String MODELO_ID = "modeloId";

    private final String entrada;
    private final ProcessadorDeEventos validador;
    private final Catalogo catalogo;

    /**
     * @param entrada   endpoint de onde a rota consome o JSON dos eventos; {@link #ENTRADA} em produção
     * @param validador confere o tipo e a versão do esquema
     * @param catalogo  a API de catálogo
     */
    public RotaDePromocao(String entrada, ProcessadorDeEventos validador, Catalogo catalogo) {
        this.entrada = Objects.requireNonNull(entrada, "entrada");
        this.validador = Objects.requireNonNull(validador, "validador");
        this.catalogo = Objects.requireNonNull(catalogo, "catalogo");
    }

    @Override
    public void configure() {
        onException(RuntimeException.class)
                .handled(true)
                .log(LoggingLevel.ERROR, LOG,
                        "Evento ${exchangeProperty.eventoId} não registrado no catálogo: ${exception.message}");

        from(entrada).routeId(ID_DA_ROTA)
                .process(this::validar)
                .filter(exchangeProperty(EVENTO).isNotNull())
                    .process(this::garantirDatasets)
                    .process(this::garantirModelo)
                    .process(this::criarVersao)
                .end();
    }

    private void validar(Exchange troca) {
        validador.validar(troca.getIn().getBody(String.class))
                .ifPresent(evento -> {
                    troca.setProperty(EVENTO, evento);
                    troca.setProperty(EVENTO_ID, evento.eventoId());
                });
    }

    private void garantirDatasets(Exchange troca) {
        for (DatasetDoEvento dataset : evento(troca).dados().datasets()) {
            if (catalogo.datasetPorHash(dataset.hashSha256()).isEmpty()) {
                String id = catalogo.cadastrarDataset(dataset);
                LOG.info("Dataset {} {} cadastrado no catálogo com o id {}.", dataset.nome(), dataset.versao(), id);
            }
        }
    }

    private void garantirModelo(Exchange troca) {
        EventoVersaoPromovida.Dados dados = evento(troca).dados();
        String modeloId = catalogo.modeloPorNome(dados.modeloNome()).orElseGet(() -> {
            String id = catalogo.criarModelo(dados.modeloNome(), dados.tarefa(), dados.projeto());
            LOG.info("Modelo {} criado no catálogo com o id {}.", dados.modeloNome(), id);
            return id;
        });
        troca.setProperty(MODELO_ID, modeloId);
    }

    private void criarVersao(Exchange troca) {
        EventoVersaoPromovida evento = evento(troca);
        EventoVersaoPromovida.Dados dados = evento.dados();
        VersaoRegistrada versao;
        try {
            versao = catalogo.criarVersao(troca.getProperty(MODELO_ID, String.class), evento);
        } catch (RespostaDeErroException e) {
            if (e.getStatus() != 409) {
                throw e;
            }
            // A origem (instalacaoId, execucaoId) já virou versão: o evento chegou de novo.
            troca.setProperty(JA_PROCESSADO, true);
            LOG.info("Evento {} já processado: a execução {} da instalação {} já é uma versão do modelo {}. "
                    + "Nada foi criado.", evento.eventoId(), dados.execucaoId(), dados.instalacaoId(), dados.modeloNome());
            return;
        }
        troca.getIn().setBody(versao);
        LOG.info("Evento {} registrado: execução {} da instalação {} virou a versão {} do modelo {} (id {}, {}).",
                evento.eventoId(), dados.execucaoId(), dados.instalacaoId(), versao.numero(), dados.modeloNome(),
                versao.id(), versao.estagio());
    }

    private static EventoVersaoPromovida evento(Exchange troca) {
        return troca.getProperty(EVENTO, EventoVersaoPromovida.class);
    }
}
