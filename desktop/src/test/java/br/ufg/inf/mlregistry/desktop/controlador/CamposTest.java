package br.ufg.inf.mlregistry.desktop.controlador;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class CamposTest {

    @Test
    void obrigatorioTiraOsEspacosDasPontas() {
        assertThat(Campos.obrigatorio("  churn ", "o nome")).isEqualTo("churn");
    }

    @Test
    void obrigatorioVazioPedeOCampo() {
        assertThatThrownBy(() -> Campos.obrigatorio("   ", "o nome"))
                .isInstanceOf(EntradaInvalidaException.class)
                .hasMessage("Informe o nome.");
        assertThatThrownBy(() -> Campos.obrigatorio(null, "o algoritmo"))
                .hasMessage("Informe o algoritmo.");
    }

    @Test
    void opcionalEmBrancoViraNulo() {
        assertThat(Campos.opcional("  ")).isNull();
        assertThat(Campos.opcional(null)).isNull();
        assertThat(Campos.opcional(" baseline ")).isEqualTo("baseline");
    }

    @Test
    void numeroAceitaPontoOuVirgula() {
        assertThat(Campos.numero("0.9134", "a métrica auc")).isEqualTo(0.9134);
        assertThat(Campos.numero(" 0,9134 ", "a métrica auc")).isEqualTo(0.9134);
        assertThat(Campos.numero("-3", "a métrica auc")).isEqualTo(-3.0);
    }

    @Test
    void numeroInvalidoExplicaOFormato() {
        for (String invalido : new String[] {"alto", "", "NaN", "Infinity", "1,000.5", "1e999", "-1e999"}) {
            assertThatThrownBy(() -> Campos.numero(invalido, "a métrica auc"))
                    .as(invalido)
                    .isInstanceOf(EntradaInvalidaException.class)
                    .hasMessage("A métrica auc precisa ser um número, como 0,91.");
        }
    }

    @Test
    void contagemOpcionalAceitaZeroEVazio() {
        assertThat(Campos.contagemOpcional("5000000000", "o número de linhas")).isEqualTo(5_000_000_000L);
        assertThat(Campos.contagemOpcional("0", "o número de linhas")).isZero();
        assertThat(Campos.contagemOpcional(" ", "o número de linhas")).isNull();
    }

    @Test
    void contagemNegativaOuQuebradaERecusada() {
        for (String invalido : new String[] {"-1", "1.5", "mil"}) {
            assertThatThrownBy(() -> Campos.contagemOpcional(invalido, "o número de linhas"))
                    .as(invalido)
                    .isInstanceOf(EntradaInvalidaException.class)
                    .hasMessage("O número de linhas precisa ser um inteiro maior ou igual a zero.");
        }
    }

    @Test
    void dataHoraNoFormatoBrasileiro() {
        assertThat(Campos.dataHoraOpcional("03/12/2026 09:15", "o início"))
                .isEqualTo(LocalDateTime.of(2026, 12, 3, 9, 15));
        assertThat(Campos.dataHoraOpcional("", "o início")).isNull();
    }

    @Test
    void dataHoraForaDoFormatoOuInexistenteERecusada() {
        for (String invalida : new String[] {"2026-12-03 09:15", "31/02/2026 10:00", "03/12/2026", "03/12/2026 25:00"}) {
            assertThatThrownBy(() -> Campos.dataHoraOpcional(invalida, "o início"))
                    .as(invalida)
                    .isInstanceOf(EntradaInvalidaException.class)
                    .hasMessage("Informe o início no formato dd/mm/aaaa hh:mm, como 03/12/2026 09:15.");
        }
    }

    @Test
    void formataDataHoraNoMesmoFormatoDaEntrada() {
        assertThat(Campos.formatar(LocalDateTime.of(2026, 12, 3, 9, 15))).isEqualTo("03/12/2026 09:15");
        assertThat(Campos.formatar(null)).isEmpty();
    }

    @Test
    void fimAntesDoInicioERecusado() {
        LocalDateTime inicio = LocalDateTime.of(2026, 12, 3, 9, 15);

        assertThatThrownBy(() -> Campos.conferirPeriodo(inicio, inicio.minusMinutes(1)))
                .isInstanceOf(EntradaInvalidaException.class)
                .hasMessage("O fim não pode ser antes do início.");
    }

    @Test
    void periodoIncompletoOuNaOrdemCertaEAceito() {
        LocalDateTime inicio = LocalDateTime.of(2026, 12, 3, 9, 15);

        Campos.conferirPeriodo(inicio, inicio);
        Campos.conferirPeriodo(inicio, null);
        Campos.conferirPeriodo(null, inicio);
    }

    @Test
    void registroQueSumiuDuranteAAlteracaoSugereCadastrarOutro() {
        assertThat(Campos.sumiu("projeto"))
                .isInstanceOf(EntradaInvalidaException.class)
                .hasMessage("Este projeto não existe mais, talvez tenha sido removido. Clique em Novo para cadastrar outro.");
    }

    @Test
    void dataHoraSemMudancaNoTextoMantemOsSegundosGravados() {
        LocalDateTime gravado = LocalDateTime.of(2026, 12, 3, 9, 15, 42);

        assertThat(Campos.dataHoraOpcional("03/12/2026 09:15", "o início", gravado)).isEqualTo(gravado);
        assertThat(Campos.dataHoraOpcional("03/12/2026 09:16", "o início", gravado))
                .isEqualTo(LocalDateTime.of(2026, 12, 3, 9, 16));
        assertThat(Campos.dataHoraOpcional("", "o início", gravado)).isNull();
        assertThat(Campos.dataHoraOpcional("03/12/2026 09:15", "o início", null))
                .isEqualTo(LocalDateTime.of(2026, 12, 3, 9, 15));
    }
}
