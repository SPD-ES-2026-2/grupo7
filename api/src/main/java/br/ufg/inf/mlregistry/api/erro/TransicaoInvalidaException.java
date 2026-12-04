package br.ufg.inf.mlregistry.api.erro;

import static java.util.stream.Collectors.joining;

import br.ufg.inf.mlregistry.comum.Estagio;
import java.util.Arrays;

/**
 * Mudança de estágio fora do ciclo da seção 4.5. Vira HTTP 422.
 */
public class TransicaoInvalidaException extends RuntimeException {

    public TransicaoInvalidaException(Estagio atual, Estagio destino) {
        super("Não é possível passar de " + atual + " para " + destino + ". " + destinosPermitidos(atual));
    }

    private static String destinosPermitidos(Estagio atual) {
        String permitidos = Arrays.stream(Estagio.values())
                .filter(atual::podeIrPara)
                .map(Estagio::name)
                .collect(joining(", "));
        return permitidos.isEmpty()
                ? atual + " é um estágio final."
                : "A partir de " + atual + ", os destinos permitidos são: " + permitidos + ".";
    }
}
