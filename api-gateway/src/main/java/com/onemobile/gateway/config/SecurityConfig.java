package com.onemobile.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

/**
 * Edge authentication: every request except health/docs must carry a valid JWT. The gateway
 * validates the token signature against Keycloak's JWKS and the {@code iss}/{@code exp} claims
 * (issuer configured via {@code spring.security.oauth2.resourceserver.jwt.issuer-uri}).
 *
 * <p>Coarse authorization happens here; fine-grained {@code @PreAuthorize} runs inside each
 * service (defence in depth).
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        http
            .csrf(ServerHttpSecurity.CsrfSpec::disable)   // stateless JWT; no CSRF cookie
            .authorizeExchange(ex -> ex
                .pathMatchers(
                    "/actuator/health/**",
                    "/actuator/prometheus",
                    "/fallback/**",
                    "/v3/api-docs/**",
                    "/swagger-ui/**"
                ).permitAll()
                // customer self-service is open to authenticated users; role checks live downstream
                .pathMatchers("/api/v1/**").authenticated()
                .anyExchange().authenticated()
            )
            .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()));
        return http.build();
    }
}
