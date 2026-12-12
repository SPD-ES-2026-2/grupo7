package br.ufg.inf.mlregistry.integrador;

import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida;
import br.ufg.inf.mlregistry.comum.EventoVersaoPromovida.DatasetDoEvento;
import br.ufg.inf.mlregistry.comum.EventoVersaoRegistrada;
import java.time.Clock;
import java.time.Duration;
import java.util.Objects;
import org.apache.camel.Exchange;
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
 *
 * <p>Retorno (F5): com a versão criada, ou achada pela origem quando o evento já tinha sido
 * processado, a rota avisa o desktop. Uma falha nesse aviso só vai para o log: a versão já está no
 * catálogo, e o desktop a encontra pela API ao abrir.
 *
 * <p>Falhas (F3): com a API fora do ar, demorando demais ou respondendo 5xx, o passo que falhou é
 * repetido {@value #NOVAS_TENTATIVAS} vezes, com espera crescente. Se continuar falhando, ou se a
 * API responder 4xx, o evento vai para a fila de erros com a mensagem original.
 */
public final class RotaDePromocao extends RouteBuilder {

    /** Endpoint em que o assinante do Redis entrega as mensagens. */
    public static final String ENTRADA = "seda:eventos";
    static final String ID_DA_ROTA = "promocao";
    /** Propriedade da troca que marca o evento cuja versão já existia no catálogo. */
    static final String JA_PROCESSADO = "jaProcessado";

    /** Novas tentativas depois da primeira, para falhas que podem passar sozinhas. */
    public static final int NOVAS_TENTATIVAS = 3;
    /** Espera antes da primeira nova tentativa; dobra a cada uma (1 s, 2 s, 4 s). */
    public static final Duration PRIMEIRA_ESPERA = Duration.ofSeconds(1);

    private static final Logger LOG = LoggerFactory.getLogger(RotaDePromocao.class);
    private static final String MENSAGEM = "mensagem";
    private static final String EVENTO = "evento";
    private static final String EVENTO_ID = "eventoId";
    private static final String TENTATIVAS = "tentativas";
    private static final String MODELO_ID = "modeloId";

    private final String entrada;
    private final ProcessadorDeEventos validador;
    private final Catalogo catalogo;
    private final FilaDeErros filaDeErros;
    private final RetornoAoDesktop retorno;
    private final Duration primeiraEspera;
    private final Clock relogio;

    /**
     * @param entrada        endpoint de onde a rota consome o JSON dos eventos; {@link #ENTRADA} em produção
     * @param validador      confere o tipo e a versão do esquema
     * @param catalogo       a API de catálogo
     * @param filaDeErros    para onde vão os eventos que não puderam ser registrados
     * @param retorno        avisa o desktop da versão registrada
     * @param primeiraEspera espera antes da primeira nova tentativa; {@link #PRIMEIRA_ESPERA} em produção
     * @param relogio        dá o instante gravado na fila de erros
     */
    public RotaDePromocao(String entrada, ProcessadorDeEventos validador, Catalogo catalogo, FilaDeErros filaDeErros,
            RetornoAoDesktop retorno, Duration primeiraEspera, Clock relogio) {
        this.entrada = Objects.requireNonNull(entrada, "entrada");
        this.validador = Objects.requireNonNull(validador, "validador");
        this.catalogo = Objects.requireNonNull(catalogo, "catalogo");
        this.filaDeErros = Objects.requireNonNull(filaDeErros, "filaDeErros");
        this.retorno = Objects.requireNonNull(retorno, "retorno");
        this.primeiraEspera = Objects.requireNonNull(primeiraEspera, "primeiraEspera");
        this.relogio = Objects.requireNonNull(relogio, "relogio");
    }

    @Override
    public void configure() {
        onException(ApiForaDoArException.class, RespostaDeErroException.class)
                .onWhen(troca -> podePassarSozinha(troca.getException()))
                .maximumRedeliveries(NOVAS_TENTATIVAS)
                .redeliveryDelay(primeiraEspera.toMillis())
                .useExponentialBackOff()
                .backOffMultiplier(2)
                .logRetryAttempted(false)
                .logExhausted(false)
                .onRedelivery(this::avisarNovaTentativa)
                .handled(true)
                .process(this::guardarNaFilaDeErros);

        onException(Exception.class)
                .logExhausted(false)
                .handled(true)
                .process(this::guardarNaFilaDeErros);

        from(entrada).routeId(ID_DA_ROTA)
                .setProperty(MENSAGEM, body())
                .process(this::validar)
                .filter(exchangeProperty(EVENTO).isNotNull())
                    .process(this::garantirDatasets)
                    .process(this::garantirModelo)
                    .process(this::criarVersao)
                .process(this::devolverAoDesktop)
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

    private void devolverAoDesktop(Exchange troca) {
        EventoVersaoPromovida evento = evento(troca);
        EventoVersaoPromovida.Dados dados = evento.dados();
        try {
            VersaoRegistrada versao = troca.getProperty(JA_PROCESSADO, false, Boolean.class)
                    ? catalogo.versaoPorOrigem(dados.instalacaoId(), dados.execucaoId())
                            .orElseThrow(() -> new IllegalStateException("a API respondeu 409, mas não achou "
                                    + "a versão pela origem"))
                    : troca.getIn().getBody(VersaoRegistrada.class);
            retorno.devolver(EventoVersaoRegistrada.da(evento, troca.getProperty(MODELO_ID, String.class),
                    versao.id(), versao.numero(), versao.estagio(), relogio));
            LOG.info("Retorno do evento {} publicado: versão {} do modelo {} ({}).", evento.eventoId(),
                    versao.numero(), dados.modeloNome(), versao.estagio());
        } catch (RuntimeException e) {
            // A versão já está no catálogo; o desktop a encontra pela API ao abrir.
            LOG.warn("Evento {}: a versão está no catálogo, mas o retorno ao desktop falhou ({}). "
                    + "O desktop sincroniza pela API ao abrir.", evento.eventoId(), e.getMessage());
        }
    }

    /** API fora do ar, demora ou erro 5xx podem passar sozinhos; um 4xx se repetiria igual. */
    private static boolean podePassarSozinha(Throwable falha) {
        return falha instanceof ApiForaDoArException
                || falha instanceof RespostaDeErroException resposta && resposta.getStatus() >= 500;
    }

    private void avisarNovaTentativa(Exchange troca) {
        int tentativa = troca.getIn().getHeader(Exchange.REDELIVERY_COUNTER, 1, Integer.class);
        // O Camel não deixa o contador no fim das tentativas, então a rota guarda o seu.
        troca.setProperty(TENTATIVAS, tentativa + 1);
        LOG.warn("Evento {}: {}. Nova tentativa ({} de {}).", troca.getProperty(EVENTO_ID),
                falha(troca).getMessage(), tentativa, NOVAS_TENTATIVAS);
    }

    private void guardarNaFilaDeErros(Exchange troca) {
        String eventoId = troca.getProperty(EVENTO_ID, String.class);
        int tentativas = troca.getProperty(TENTATIVAS, 1, Integer.class);
        String erro = String.valueOf(falha(troca).getMessage());
        String mensagem = troca.getProperty(MENSAGEM, String.class);
        try {
            filaDeErros.guardar(new EntradaDaFilaDeErros(mensagem, eventoId, erro, tentativas, relogio.instant()));
        } catch (RuntimeException e) {
            // Sem a fila, o log é o único registro do evento: vai a mensagem inteira.
            LOG.error("Evento {} não registrado ({}) e não guardado na fila de erros ({}). Mensagem: {}",
                    eventoId, erro, e.getMessage(), mensagem);
            return;
        }
        LOG.error("Evento {} foi para a fila de erros depois de {} tentativa(s): {}", eventoId, tentativas, erro);
    }

    private static Throwable falha(Exchange troca) {
        Throwable falha = troca.getException();
        return falha != null ? falha : troca.getProperty(Exchange.EXCEPTION_CAUGHT, Throwable.class);
    }

    private static EventoVersaoPromovida evento(Exchange troca) {
        return troca.getProperty(EVENTO, EventoVersaoPromovida.class);
    }
}
