package br.ufg.inf.mlregistry.api;

import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MapSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Ajustes no contrato que o Springdoc gera. Sem eles, as respostas de erro apareceriam com o
 * corpo da resposta de sucesso, porque o Springdoc deduz o corpo do tipo de retorno do método.
 */
@Configuration
class DocumentacaoDaApi {

    private static final String PROBLEMA = "Problema";
    private static final String TIPO_DO_PROBLEMA = "application/problem+json";

    /** Toda resposta 4xx e 5xx documentada sai como problem+json, como o {@code TratamentoDeErros} devolve. */
    @Bean
    OpenApiCustomizer errosComoProblemDetail() {
        return openApi -> {
            openApi.getComponents().addSchemas(PROBLEMA, problema());
            Content erro = new Content().addMediaType(TIPO_DO_PROBLEMA,
                    new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + PROBLEMA)));
            openApi.getPaths().values().forEach(caminho -> caminho.readOperations().forEach(operacao ->
                    operacao.getResponses().forEach((codigo, resposta) -> {
                        if (codigo.startsWith("4") || codigo.startsWith("5")) {
                            resposta.setContent(erro);
                        }
                    })));
        };
    }

    private static Schema<?> problema() {
        return new ObjectSchema()
                .description("Erro no formato da RFC 9457")
                .addProperty("type", new StringSchema().format("uri"))
                .addProperty("title", new StringSchema())
                .addProperty("status", new IntegerSchema())
                .addProperty("detail", new StringSchema())
                .addProperty("instance", new StringSchema().format("uri"))
                .addProperty("campos", new MapSchema()
                        .additionalProperties(new StringSchema())
                        .description("Nos erros de validação, a mensagem de cada campo inválido"));
    }
}
