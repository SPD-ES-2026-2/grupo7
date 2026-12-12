package br.ufg.inf.mlregistry.desktop.promocao;

import br.ufg.inf.mlregistry.desktop.promocao.ResultadoPromocao.Entrega;

/**
 * Resultado do reenvio das promoções pendentes.
 *
 * @param pendentes quantas promoções estavam pendentes no começo
 * @param enviadas  quantas foram recebidas por algum assinante e passaram a ENVIADO
 * @param parada    por que o reenvio parou antes do fim ({@link Entrega#SEM_ASSINANTE} ou
 *                  {@link Entrega#REDIS_FORA_DO_AR}), ou {@code null} se passou por todas
 */
public record ResultadoReenvio(int pendentes, int enviadas, Entrega parada) {

    /** Se todas as pendentes passaram a ENVIADO. */
    public boolean completo() {
        return enviadas == pendentes;
    }

    /** Frase mostrada na tela depois do reenvio. */
    public String mensagem() {
        if (pendentes == 0) {
            return "Nenhuma promoção pendente para reenviar.";
        }
        String reenviadas = enviadas + " de " + pendentes
                + (pendentes == 1 ? " promoção pendente reenviada." : " promoções pendentes reenviadas.");
        if (completo()) {
            return reenviadas;
        }
        String motivo = parada == null ? "O envio de alguma delas não foi registrado."
                : switch (parada) {
                    case SEM_ASSINANTE -> "Nenhum integrador recebeu o evento.";
                    case REDIS_FORA_DO_AR -> "O Redis não respondeu.";
                    case ENTREGUE, ENTREGUE_SEM_REGISTRO -> "O envio de alguma delas não foi registrado.";
                };
        return reenviadas + " " + motivo + " As outras continuam pendentes.";
    }
}
