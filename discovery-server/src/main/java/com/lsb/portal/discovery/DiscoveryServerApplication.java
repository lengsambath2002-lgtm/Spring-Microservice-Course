package com.lsb.portal.discovery;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

// Topic 9 (Service Discovery): the phone book of the system.
// Every service registers "my name + my address" here, and callers ask
// "where is employee-service?" instead of hard-coding URLs.
// Dashboard: http://localhost:8761
@SpringBootApplication
@EnableEurekaServer
public class DiscoveryServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(DiscoveryServerApplication.class, args);
    }
}
