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
        /**
         * Algum assinante recebeu o evento, mas a gravação do ENVIADO falhou: a promoção ficou
         * PENDENTE, e o reenvio repetirá um evento que o integrador já recebeu.
         */
        ENTREGUE_SEM_REGISTRO,
        /** O Redis aceitou o evento, mas ninguém assinava o canal: a promoção ficou PENDENTE. */
        SEM_ASSINANTE,
        /** O Redis não respondeu: a promoção ficou PENDENTE. */
        REDIS_FORA_DO_AR
    }

    /** Frase mostrada na tela depois da promoção. */
    public String mensagem() {
        String promovida = "Execução nº " + execucaoId + " promovida";
        String quantos = assinantes + (assinantes == 1 ? " assinante" : " assinantes");
        return switch (entrega) {
            case ENTREGUE -> promovida + ". O evento chegou a " + quantos + ".";
            case ENTREGUE_SEM_REGISTRO -> promovida + " e o evento chegou a " + quantos
                    + ", mas não foi possível registrar o envio. A promoção ficou pendente.";
            case SEM_ASSINANTE -> promovida + ", mas nenhum integrador recebeu o evento. A promoção ficou pendente.";
            case REDIS_FORA_DO_AR -> promovida + ", mas o Redis não respondeu. A promoção ficou pendente.";
        };
    }
}
