package com.lsb.portal.department.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Title shown in Swagger UI (http://localhost:8082/swagger-ui.html)
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI departmentServiceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Department Service API")
                        .description("Manage the company's departments")
                        .version("0.0.1"));
    }
}
