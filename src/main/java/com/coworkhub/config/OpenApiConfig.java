package com.coworkhub.config;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Swagger UI configuration: API info, Bearer JWT scheme (Authorize button) and groups. */
@Configuration
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT",
        description = "Token obtenido en POST /auth/login")
public class OpenApiConfig {

    @Bean
    public OpenAPI coworkHubOpenApi() {
        return new OpenAPI().info(new Info()
                .title("CoWorkHub API")
                .version("1.0.0")
                .description("API REST para gestionar una red de coworking: miembros, salas, planes y reservas."));
    }

    @Bean
    public GroupedOpenApi allGroup() {
        return GroupedOpenApi.builder().group("0-completa").pathsToMatch("/**").build();
    }

    @Bean
    public GroupedOpenApi authGroup() {
        return GroupedOpenApi.builder().group("1-autenticacion").pathsToMatch("/auth/**").build();
    }

    @Bean
    public GroupedOpenApi catalogGroup() {
        return GroupedOpenApi.builder().group("2-catalogos")
                .pathsToMatch("/api/sedes/**", "/api/salas/**", "/api/equipamientos/**",
                        "/api/servicios-adicionales/**", "/api/planes/**").build();
    }

    @Bean
    public GroupedOpenApi memberGroup() {
        return GroupedOpenApi.builder().group("3-miembros").pathsToMatch("/api/miembros/**").build();
    }

    @Bean
    public GroupedOpenApi bookingGroup() {
        return GroupedOpenApi.builder().group("4-disponibilidad-y-reservas")
                .pathsToMatch("/api/disponibilidad/**", "/api/reservas/**").build();
    }
}
