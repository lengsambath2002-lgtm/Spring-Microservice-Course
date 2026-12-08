package com.lsb.portal.payroll.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

// Swagger UI: http://localhost:8086/swagger-ui.html
// Through the gateway: http://localhost:8080/swagger-ui.html (choose the service top right).
// Server "/" = send "Try it out" requests to whatever host shows the page (the gateway).
// The "Authorize" button takes a Keycloak access token, so you can try the secured endpoints.
@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearer-jwt";

    @Bean
    public OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Payroll Service API")
                        .description("Overtime pay from approved overtime, month working days, payroll policy")
                        .version("0.0.1"))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER))
                .servers(List.of(new Server().url("/").description("this host (the gateway)")));
    }
}
