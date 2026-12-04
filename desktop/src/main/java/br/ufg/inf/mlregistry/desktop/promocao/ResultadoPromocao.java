package br.ufg.inf.mlregistry.desktop.promocao;

/**
 * O que aconteceu com o evento de uma promoção que já foi gravada.
 *
 * @param assinantes quantos assinantes receberam o evento; zero se ele não foi entregue
 */
public record ResultadoPromocao(Long execucaoId, Entrega entrega, long assinantes) {

    /** Destino do evento depois do PUBLISH. */
    public enum Entrega {
        /** Algum assinante recebeu o evento, e a promoção passou a ENVIADO. */
        ENTREGUE,
        /** O Redis aceitou o evento, mas ninguém assinava o canal: a promoção ficou PENDENTE. */
        SEM_ASSINANTE,
        /** O Redis não respondeu: a promoção ficou PENDENTE. */
        REDIS_FORA_DO_AR
    }

    /** Frase mostrada na tela depois da promoção. */
    public String mensagem() {
        String promovida = "Execução nº " + execucaoId + " promovida";
        return switch (entrega) {
            case ENTREGUE -> promovida + ". O evento chegou a " + assinantes
                    + (assinantes == 1 ? " assinante." : " assinantes.");
            case SEM_ASSINANTE -> promovida + ", mas nenhum integrador recebeu o evento. A promoção ficou pendente.";
            case REDIS_FORA_DO_AR -> promovida + ", mas o Redis não respondeu. A promoção ficou pendente.";
        };
    }
}
