package com.lsb.spring_microservice;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI springMicroserviceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Spring Microservice API")
                        .description("Main application of the Spring microservice course project")
                        .version("0.0.1"));
    }
}
