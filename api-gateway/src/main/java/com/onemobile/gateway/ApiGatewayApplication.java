package com.onemobile.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Cloud Gateway edge service: centralised routing, Redis-backed rate limiting,
 * TLS termination, stateless JWT validation and identity-header propagation to downstream
 * services.
 */
@SpringBootApplication
public class ApiGatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
