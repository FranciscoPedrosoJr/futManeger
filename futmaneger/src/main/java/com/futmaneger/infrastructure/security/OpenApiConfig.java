package com.futmaneger.infrastructure.security;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    private static final String PROBLEM_DETAIL_SCHEMA = "#/components/schemas/ProblemDetail";
    private static final String BAD_REQUEST_RESPONSE = "#/components/responses/BadRequest";
    private static final String UNAUTHORIZED_RESPONSE = "#/components/responses/Unauthorized";
    private static final String FORBIDDEN_RESPONSE = "#/components/responses/Forbidden";
    private static final String CONFLICT_RESPONSE = "#/components/responses/Conflict";

    @Bean
    public OpenAPI futManegerOpenApi() {
        Components components = adicionarComponentes(new Components());

        return new OpenAPI()
                .info(new Info().title("FutManeger API").version("v1"))
                .components(components)
                .servers(List.of(new Server().url("/").description("Servidor atual")));
    }

    @Bean
    public OpenApiCustomizer adicionarRespostasDeSeguranca() {
        return openApi -> {
            Components components = openApi.getComponents() == null
                    ? new Components()
                    : openApi.getComponents();
            openApi.setComponents(adicionarComponentes(components));
            openApi.getPaths().forEach((path, pathItem) ->
                    pathItem.readOperationsMap().forEach((method, operation) -> {
                        if (!path.startsWith("/api/auth/")) {
                            operation.getResponses()
                                    .addApiResponse("401", new ApiResponse().$ref(UNAUTHORIZED_RESPONSE))
                                    .addApiResponse("403", new ApiResponse().$ref(FORBIDDEN_RESPONSE));
                        }
                        if (path.startsWith("/api/auth/")) {
                            operation.getResponses()
                                    .addApiResponse("400", new ApiResponse().$ref(BAD_REQUEST_RESPONSE));
                        }
                        if ("/api/auth/registrar".equals(path)
                                || "/editar/tecnico/{id}".equals(path)) {
                            operation.getResponses()
                                    .addApiResponse("409", new ApiResponse().$ref(CONFLICT_RESPONSE));
                        }
                        if ("/editar/tecnico/{id}".equals(path)) {
                            operation.getResponses()
                                    .addApiResponse("400", new ApiResponse().$ref(BAD_REQUEST_RESPONSE));
                        }
                    }));
        };
    }

    private Components adicionarComponentes(Components components) {
        return components
                .addSecuritySchemes("bearerAuth", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT"))
                .addSchemas("ProblemDetail", criarProblemDetailSchema())
                .addResponses("BadRequest", criarProblemResponse("Dados ou parâmetros inválidos"))
                .addResponses("Unauthorized", criarProblemResponse(
                        "Token ausente, inválido, revogado ou expirado"
                ))
                .addResponses("Forbidden", criarProblemResponse("Perfil ou propriedade insuficiente"))
                .addResponses("NotFound", criarProblemResponse("Recurso não encontrado"))
                .addResponses("Conflict", criarProblemResponse(
                        "E-mail já cadastrado ou atualização concorrente"
                ));
    }

    private Schema<?> criarProblemDetailSchema() {
        return new ObjectSchema()
                .addProperty("type", new StringSchema().format("uri"))
                .addProperty("title", new StringSchema())
                .addProperty("status", new IntegerSchema().format("int32"))
                .addProperty("detail", new StringSchema())
                .addProperty("instance", new StringSchema().format("uri"))
                .addProperty("timestamp", new StringSchema().format("date-time"));
    }

    private ApiResponse criarProblemResponse(String descricao) {
        io.swagger.v3.oas.models.media.MediaType mediaType =
                new io.swagger.v3.oas.models.media.MediaType()
                        .schema(new Schema<>().$ref(PROBLEM_DETAIL_SCHEMA));
        return new ApiResponse()
                .description(descricao)
                .content(new Content().addMediaType("application/problem+json", mediaType));
    }
}
