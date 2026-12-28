package com.luxspend.backend.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.junit.jupiter.api.Test;

class OpenApiConfigurationTest {

    @Test
    void openApiDeclaresJwtAndCsrfSecuritySchemes() {
        OpenAPI openApi = new OpenApiConfiguration().luxSpendOpenApi();

        assertEquals("LuxSpend API", openApi.getInfo().getTitle());
        assertEquals("v1", openApi.getInfo().getVersion());
        assertNotNull(openApi.getComponents().getSecuritySchemes().get("bearerAuth"));
        assertNotNull(openApi.getComponents().getSecuritySchemes().get("csrfToken"));
    }

    @Test
    void customizerAssignsSecurityRequirementsByEndpointAndMethod() {
        Operation publicPost = new Operation();
        Operation loginGet = new Operation();
        Operation protectedGet = new Operation();
        Operation protectedPost = new Operation();
        Operation csrfGet = new Operation();
        Paths paths = new Paths()
                .addPathItem("/api/v1/auth/login", new PathItem().get(loginGet).post(publicPost))
                .addPathItem("/api/v1/accounts", new PathItem().get(protectedGet).post(protectedPost))
                .addPathItem("/api/v1/auth/csrf", new PathItem().get(csrfGet));

        new OpenApiConfiguration().apiSecurityRequirements().customise(new OpenAPI().paths(paths));

        assertHasSchemes(publicPost.getSecurity().getFirst(), "csrfToken");
        assertHasSchemes(loginGet.getSecurity().getFirst(), "bearerAuth");
        assertHasSchemes(protectedGet.getSecurity().getFirst(), "bearerAuth");
        assertHasSchemes(protectedPost.getSecurity().getFirst(), "bearerAuth", "csrfToken");
        assertEquals(List.of(), csrfGet.getSecurity());
    }

    @Test
    void customizerAcceptsOpenApiWithoutPaths() {
        new OpenApiConfiguration().apiSecurityRequirements().customise(new OpenAPI());
    }

    private static void assertHasSchemes(SecurityRequirement requirement, String... expected) {
        for (String scheme : expected) {
            assertEquals(List.of(), requirement.get(scheme));
        }
        assertEquals(expected.length, requirement.size());
    }
}
