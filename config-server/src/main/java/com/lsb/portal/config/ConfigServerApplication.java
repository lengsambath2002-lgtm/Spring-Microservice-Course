package com.lsb.portal.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.config.server.EnableConfigServer;

// Topic 11 (Spring Cloud Config): one place for every service's settings.
// Each service asks  GET http://config-server:8888/{application}/{profile}
// and gets application.yml (shared) + {application}.yml from config-repo/.
@SpringBootApplication
@EnableConfigServer
public class ConfigServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(ConfigServerApplication.class, args);
    }
}
