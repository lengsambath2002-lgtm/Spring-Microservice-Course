package com.lsb.portal.approval;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

// One place for approvals: who approves whom (approval lines) and the level-by-level workflow of
// every kind of request (leave, overtime, ...). The services that own the requests create an approval,
// get a callback before the final "approve", and follow every change through RabbitMQ events.
@SpringBootApplication
@EnableFeignClients
public class ApprovalServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApprovalServiceApplication.class, args);
    }
}
