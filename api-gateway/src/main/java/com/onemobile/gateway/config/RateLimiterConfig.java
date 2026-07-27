package com.onemobile.gateway.config;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jwt.Jwt;
import reactor.core.publisher.Mono;

/**
 * Key resolvers for the Redis-backed {@code RequestRateLimiter}. Rate limiting is per
 * authenticated user (JWT subject) so a single tenant can't exhaust the shared quota; falls
 * back to client IP for unauthenticated paths.
 */
@Configuration
public class RateLimiterConfig {

    /** Limit per authenticated user (JWT {@code sub}). */
    @Bean
    @Primary
    KeyResolver userKeyResolver() {
        return exchange -> exchange.getPrincipal()
                .filter(p -> p instanceof org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken)
                .cast(org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken.class)
                .map(token -> ((Jwt) token.getToken()).getSubject())
                .switchIfEmpty(ipKeyResolver().resolve(exchange));
    }

    /** Fallback: limit per client IP. */
    @Bean
    KeyResolver ipKeyResolver() {
        return exchange -> Mono.just(
                exchange.getRequest().getRemoteAddress() != null
                        ? exchange.getRequest().getRemoteAddress().getAddress().getHostAddress()
                        : "unknown");
    }
}
