package br.ufg.inf.mlregistry.comum;

import static br.ufg.inf.mlregistry.comum.Estagio.ARCHIVED;
import static br.ufg.inf.mlregistry.comum.Estagio.NENHUM;
import static br.ufg.inf.mlregistry.comum.Estagio.PRODUCTION;
import static br.ufg.inf.mlregistry.comum.Estagio.STAGING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

class EstagioTest {

    /** As 16 combinações de origem e destino, com a resposta esperada (seção 4.5). */
    static Stream<Arguments> transicoes() {
        return Stream.of(
                arguments(NENHUM, NENHUM, false),
                arguments(NENHUM, STAGING, true),
                arguments(NENHUM, PRODUCTION, false),
                arguments(NENHUM, ARCHIVED, true),
                arguments(STAGING, NENHUM, false),
                arguments(STAGING, STAGING, false),
                arguments(STAGING, PRODUCTION, true),
                arguments(STAGING, ARCHIVED, true),
                arguments(PRODUCTION, NENHUM, false),
                arguments(PRODUCTION, STAGING, false),
                arguments(PRODUCTION, PRODUCTION, false),
                arguments(PRODUCTION, ARCHIVED, true),
                arguments(ARCHIVED, NENHUM, false),
                arguments(ARCHIVED, STAGING, false),
                arguments(ARCHIVED, PRODUCTION, false),
                arguments(ARCHIVED, ARCHIVED, false));
    }

    @ParameterizedTest(name = "{0} -> {1}: {2}")
    @MethodSource("transicoes")
    void segueODiagramaDeEstados(Estagio origem, Estagio destino, boolean permitida) {
        assertThat(origem.podeIrPara(destino)).isEqualTo(permitida);
    }

    @ParameterizedTest
    @EnumSource(Estagio.class)
    void destinoNuloNuncaEPermitido(Estagio origem) {
        assertThat(origem.podeIrPara(null)).isFalse();
    }
}
