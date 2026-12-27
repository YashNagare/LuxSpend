package com.luxspend.backend.config;

import java.util.List;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.PathItem.HttpMethod;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {

    @Bean
    OpenAPI luxSpendOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("LuxSpend API")
                        .version("v1")
                        .description("API documentation for LuxSpend. Write operations require a CSRF token."))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Access token returned by registration or login."))
                        .addSecuritySchemes("csrfToken", new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name("X-XSRF-TOKEN")
                                .description("Value of the XSRF-TOKEN cookie from GET /api/v1/auth/csrf.")));
    }

    @Bean
    OpenApiCustomizer apiSecurityRequirements() {
        return openApi -> {
            Paths paths = openApi.getPaths();
            if (paths == null) {
                return;
            }
            paths.forEach((path, pathItem) -> pathItem.readOperationsMap().forEach((method, operation) -> {
                if (isPublicAuthEndpoint(path, method)) {
                    operation.setSecurity(requiresCsrf(method)
                            ? List.of(new SecurityRequirement().addList("csrfToken"))
                            : List.of());
                    return;
                }

                SecurityRequirement requirement = new SecurityRequirement().addList("bearerAuth");
                if (requiresCsrf(method)) {
                    requirement.addList("csrfToken");
                }
                operation.setSecurity(List.of(requirement));
            }));
        };
    }

    private static boolean isPublicAuthEndpoint(String path, HttpMethod method) {
        if (path.equals("/api/v1/auth/csrf")) {
            return method == HttpMethod.GET;
        }
        if (method != HttpMethod.POST) {
            return false;
        }
        return switch (path) {
            case "/api/v1/auth/register",
                    "/api/v1/auth/login",
                    "/api/v1/auth/refresh",
                    "/api/v1/auth/logout" -> true;
            default -> false;
        };
    }

    private static boolean requiresCsrf(HttpMethod method) {
        return switch (method) {
            case POST, PUT, PATCH, DELETE -> true;
            default -> false;
        };
    }
}
