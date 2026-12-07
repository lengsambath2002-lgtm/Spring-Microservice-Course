package com.lsb.portal.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// Topic 10 (API Gateway): the ONE door into the system (http://localhost:8080).
//   - routes /api/employees/** → lb://employee-service, ... (config-repo/api-gateway.yml)
//   - lb:// = look the service up in Eureka and load-balance between its instances
//   - 1st security check: is the JWT valid? (SecurityConfig). Services do the 2nd check (roles).
// Built on Spring WebFlux (reactive, non-blocking), so it can hold many connections with few threads.
@SpringBootApplication
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
