package br.ufg.inf.mlregistry.api;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/**
 * Ponto de entrada da API de catálogo do MLRegistry.
 */
@SpringBootApplication
public class ApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiApplication.class, args);
    }

    /** Relógio dos serviços; os testes trocam por um relógio parado. */
    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }
}
