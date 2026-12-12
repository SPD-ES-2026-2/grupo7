package br.ufg.inf.mlregistry.api;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;
import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.PropertySource;

/**
 * Ponto de entrada da API de catálogo do MLRegistry.
 */
@SpringBootApplication
@PropertySource("classpath:springdoc.properties")
@OpenAPIDefinition(info = @Info(
        title = "MLRegistry API",
        version = "0.1.0",
        description = "Catálogo de modelos, versões e datasets do MLRegistry. Erros seguem a RFC 9457 "
                + "(application/problem+json)."),
        servers = @Server(url = "http://localhost:8080", description = "API local (mvn -pl api spring-boot:run)"))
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
