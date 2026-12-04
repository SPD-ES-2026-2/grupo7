package br.ufg.inf.mlregistry.api.catalogo;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Relógio parado, para os testes conferirem as datas gravadas pelos serviços.
 */
@TestConfiguration
class RelogioDeTeste {

    static final Instant AGORA = Instant.parse("2026-12-03T12:00:00Z");

    @Bean
    @Primary
    Clock relogioDeTeste() {
        return Clock.fixed(AGORA, ZoneOffset.UTC);
    }
}
