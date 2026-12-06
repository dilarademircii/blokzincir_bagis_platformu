package com.proje.blokzincirbagisplatformu.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        final String securitySchemeName = "bearerAuth";
        OpenAPI openApi = new OpenAPI()
                .addSecurityItem(new SecurityRequirement().addList(securitySchemeName))
                .components(new Components()
                        .addSecuritySchemes(securitySchemeName,
                                new SecurityScheme()
                                        .name(securitySchemeName)
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                                        .description(
                                                "Bearer wallet token; role rules are enforced by each API endpoint.")));
        openApi.addExtension(
                "x-api-authentication",
                "Wallet challenge and account registration routes are anonymous; protected routes require bearer authentication.");
        return openApi;
    }

    @Bean
    public OpenApiCustomizer anonymousWalletOperations() {
        return openApi -> {
            List<String> anonymousPaths = List.of(
                    "/api/auth/wallet/nonce",
                    "/api/auth/wallet/verify",
                    "/api/kullanicilar/kayit");
            anonymousPaths.forEach(path -> {
                if (openApi.getPaths().containsKey(path)) {
                    openApi.getPaths().get(path).readOperations()
                            .forEach(operation -> operation.setSecurity(List.of()));
                }
            });
            List.of("/api/kampanyalar", "/api/kampanyalar/{id}")
                    .forEach(path -> {
                        var pathItem = openApi.getPaths().get(path);
                        if (pathItem != null && pathItem.getGet() != null) {
                            pathItem.getGet().setSecurity(List.of());
                        }
                    });
        };
    }

    @Bean
    public OperationCustomizer accessPolicyDocumentation() {
        return (operation, handlerMethod) -> {
            PreAuthorize methodPolicy = AnnotatedElementUtils
                    .findMergedAnnotation(
                            handlerMethod.getMethod(), PreAuthorize.class);
            PreAuthorize classPolicy = AnnotatedElementUtils
                    .findMergedAnnotation(
                            handlerMethod.getBeanType(), PreAuthorize.class);
            PreAuthorize policy = methodPolicy != null
                    ? methodPolicy : classPolicy;
            if (policy != null) {
                String rule = policy.value();
                operation.addExtension("x-required-authorization", rule);
                String existingDescription = operation.getDescription();
                String authorization = "Authorization policy: `" + rule
                        + "`. Service-level ownership and account-status "
                        + "checks may further restrict access.";
                operation.setDescription(existingDescription == null
                        || existingDescription.isBlank()
                        ? authorization
                        : existingDescription + "\n\n" + authorization);
            }
            return operation;
        };
    }
}