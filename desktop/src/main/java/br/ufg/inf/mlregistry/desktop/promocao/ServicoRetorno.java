package br.ufg.inf.mlregistry.desktop.promocao;

import br.ufg.inf.mlregistry.comum.EventoVersaoRegistrada;
import br.ufg.inf.mlregistry.desktop.repositorio.PromocaoRepositorio;
import java.util.Objects;
import java.util.logging.Logger;

/**
 * Grava nas promoções a versão e o estágio que elas ganharam no catálogo (F5). O retorno chega
 * pelo canal {@value EventoVersaoRegistrada#CANAL} enquanto o desktop está aberto; o que se perdeu
 * com ele fechado vem da API em {@link #sincronizar()}.
 */
public class ServicoRetorno {

    private static final Logger LOG = Logger.getLogger(ServicoRetorno.class.getName());

    private final PromocaoRepositorio promocoes;
    private final String instalacaoId;
    private final CatalogoDeVersoes catalogo;

    public ServicoRetorno(PromocaoRepositorio promocoes, String instalacaoId, CatalogoDeVersoes catalogo) {
        this.promocoes = Objects.requireNonNull(promocoes, "promocoes");
        this.instalacaoId = Objects.requireNonNull(instalacaoId, "instalacaoId");
        this.catalogo = Objects.requireNonNull(catalogo, "catalogo");
    }

    /**
     * Aplica um retorno recebido pelo canal. Retornos de outras instalações, que assinam o mesmo
     * canal, e de tipo ou versão de esquema desconhecidos são ignorados. O retorno só vale se a
     * execução e o {@code eventoId} baterem com a promoção gravada: uma mensagem com a execução
     * certa e outro evento não muda nada.
     *
     * @return se alguma promoção mudou
     */
    public boolean aplicar(EventoVersaoRegistrada retorno) {
        if (!EventoVersaoRegistrada.TIPO.equals(retorno.tipo())
                || retorno.versaoEsquema() != EventoVersaoRegistrada.VERSAO_ESQUEMA) {
            LOG.warning("Retorno ignorado: tipo " + retorno.tipo() + " na versão de esquema "
                    + retorno.versaoEsquema() + " não é suportado");
            return false;
        }
        if (!instalacaoId.equals(retorno.instalacaoId())) {
            return false;
        }
        if (retorno.eventoIdDaPromocao() == null) {
            LOG.warning("Retorno ignorado: sem o eventoId da promoção da execução nº " + retorno.execucaoId());
            return false;
        }
        boolean mudou = promocoes.registrarRetorno(retorno.execucaoId(), retorno.eventoIdDaPromocao(),
                retorno.versaoId(), retorno.estagio().name());
        LOG.info("Retorno do evento " + retorno.eventoIdDaPromocao() + ": a execução nº " + retorno.execucaoId()
                + " é a versão " + retorno.numero() + " do modelo " + retorno.modeloNome() + " ("
                + retorno.estagio() + ")" + (mudou ? "" : ", que a promoção já tinha"));
        return mudou;
    }

    /**
     * Consulta na API as versões desta instalação e atualiza as promoções, inclusive o estágio de
     * versões que mudaram direto no catálogo.
     *
     * @return quantas promoções mudaram
     * @throws CatalogoIndisponivelException se a API não responder
     */
    public int sincronizar() {
        int mudaram = 0;
        for (VersaoNoCatalogo versao : catalogo.daInstalacao(instalacaoId)) {
            if (promocoes.registrarNoCatalogo(versao.execucaoId(), versao.id(), versao.estagio().name())) {
                mudaram++;
            }
        }
        return mudaram;
    }
}
