package com.lsb.portal.notification.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Configuration
public class RestClientConfig {

    // http://employee-service/... resolved through Eureka (to find the caller's department)
    @Bean
    @LoadBalanced
    RestClient.Builder loadBalancedRestClientBuilder() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(3000);
        return RestClient.builder().requestFactory(factory);
    }

    // E-mails and pushes are sent off the listener thread: a slow SMTP or push service never blocks events
    @Bean(destroyMethod = "close")
    ExecutorService deliveryExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
