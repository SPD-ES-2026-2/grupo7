package br.ufg.inf.mlregistry.desktop.promocao;

/**
 * Publica o JSON do evento de uma promoção.
 */
@FunctionalInterface
public interface PublicadorEventos {

    /**
     * @return quantos assinantes receberam o evento
     * @throws PublicacaoFalhouException se o Redis não respondeu
     */
    long publicar(String eventoJson);
}
