package br.ufg.inf.mlregistry.desktop.controlador;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;

/**
 * Converte o texto dos formulários nos valores gravados no banco. Cada método recebe o nome do
 * campo como aparece numa frase ("o nome", "a métrica auc") e, se o valor não servir, lança
 * {@link EntradaInvalidaException} com uma mensagem que diz o que digitar.
 */
final class Campos {

    private static final DateTimeFormatter DATA_HORA =
            DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm").withResolverStyle(ResolverStyle.STRICT);
    private static final Pattern NUMERO = Pattern.compile("[-+]?(\\d+([.,]\\d*)?|[.,]\\d+)([eE][-+]?\\d+)?");
    private static final Pattern CONTAGEM = Pattern.compile("\\d+");

    private Campos() {
    }

    static String obrigatorio(String texto, String campo) {
        String valor = opcional(texto);
        if (valor == null) {
            throw new EntradaInvalidaException("Informe " + campo + ".");
        }
        return valor;
    }

    /** Devolve o texto sem espaços nas pontas, ou nulo se ele estiver em branco. */
    static String opcional(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        return texto.strip();
    }

    /** Aceita vírgula ou ponto como separador decimal. */
    static double numero(String texto, String campo) {
        String valor = texto == null ? "" : texto.strip();
        // O padrão já recusa NaN; um expoente grande demais, como 1e999, vira infinito.
        double numero = NUMERO.matcher(valor).matches() ? Double.parseDouble(valor.replace(',', '.')) : Double.NaN;
        if (!Double.isFinite(numero)) {
            throw new EntradaInvalidaException(maiuscula(campo) + " precisa ser um número, como 0,91.");
        }
        return numero;
    }

    /** Inteiro maior ou igual a zero, ou nulo se o campo estiver em branco. */
    static Long contagemOpcional(String texto, String campo) {
        String valor = opcional(texto);
        if (valor == null) {
            return null;
        }
        try {
            if (CONTAGEM.matcher(valor).matches()) {
                return Long.parseLong(valor);
            }
        } catch (NumberFormatException e) {
            // Grande demais para um long: cai na mesma mensagem.
        }
        throw new EntradaInvalidaException(maiuscula(campo) + " precisa ser um inteiro maior ou igual a zero.");
    }

    /** Data e hora no formato dd/mm/aaaa hh:mm, ou nulo se o campo estiver em branco. */
    static LocalDateTime dataHoraOpcional(String texto, String campo) {
        String valor = opcional(texto);
        if (valor == null) {
            return null;
        }
        try {
            return LocalDateTime.parse(valor, DATA_HORA);
        } catch (DateTimeParseException e) {
            throw new EntradaInvalidaException(
                    "Informe " + campo + " no formato dd/mm/aaaa hh:mm, como 03/12/2026 09:15.");
        }
    }

    /**
     * Como {@link #dataHoraOpcional(String, String)}, mas devolve o valor gravado se o texto não
     * mudou. Assim os segundos, que o formulário não mostra, não se perdem ao salvar.
     */
    static LocalDateTime dataHoraOpcional(String texto, String campo, LocalDateTime gravado) {
        if (gravado != null && formatar(gravado).equals(opcional(texto))) {
            return gravado;
        }
        return dataHoraOpcional(texto, campo);
    }

    /** Formata no mesmo formato aceito por {@link #dataHoraOpcional}; nulo vira texto vazio. */
    static String formatar(LocalDateTime dataHora) {
        return dataHora == null ? "" : dataHora.format(DATA_HORA);
    }

    static void conferirPeriodo(LocalDateTime inicio, LocalDateTime fim) {
        if (inicio != null && fim != null && fim.isBefore(inicio)) {
            throw new EntradaInvalidaException("O fim não pode ser antes do início.");
        }
    }

    /** Erro para o registro que estava no formulário e foi removido enquanto era alterado. */
    static EntradaInvalidaException sumiu(String registro) {
        return new EntradaInvalidaException("Este " + registro
                + " não existe mais, talvez tenha sido removido. Clique em Novo para cadastrar outro.");
    }

    private static String maiuscula(String texto) {
        return Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }
}
