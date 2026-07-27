package com.onemobile.gateway.filter;

import com.onemobile.common.security.IdentityHeaders;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Collection;
import java.util.Map;

/**
 * After the JWT is validated, project a minimal, <em>trusted</em> identity onto downstream
 * requests as {@code X-User-*} headers. Any client-supplied identity headers are stripped first
 * so they cannot be spoofed. Downstream services still re-validate the forwarded JWT — these
 * headers are for convenience, logging and rate-limit keys, not authorization.
 */
@Component
public class IdentityPropagationFilter implements GlobalFilter, Ordered {

    @Override
    @SuppressWarnings("unchecked")
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return ReactiveSecurityContextHolder.getContext()
            .map(ctx -> ctx.getAuthentication())
            .filter(auth -> auth instanceof JwtAuthenticationToken)
            .cast(JwtAuthenticationToken.class)
            .map(token -> {
                Jwt jwt = token.getToken();
                String roles = extractRoles(jwt);
                ServerHttpRequest mutated = exchange.getRequest().mutate()
                        // strip any spoofed inbound identity headers, then set trusted values
                        .headers(h -> {
                            h.remove(IdentityHeaders.USER_ID);
                            h.remove(IdentityHeaders.USERNAME);
                            h.remove(IdentityHeaders.ROLES);
                            h.remove(IdentityHeaders.TENANT_ID);
                        })
                        .header(IdentityHeaders.USER_ID, jwt.getSubject())
                        .header(IdentityHeaders.USERNAME, str(jwt.getClaimAsString("preferred_username")))
                        .header(IdentityHeaders.ROLES, roles)
                        .header(IdentityHeaders.TENANT_ID, str(jwt.getClaimAsString("tenant_id")))
                        .build();
                return exchange.mutate().request(mutated).build();
            })
            .defaultIfEmpty(exchange)
            .flatMap(chain::filter);
    }

    private static String extractRoles(Jwt jwt) {
        Object realmAccess = jwt.getClaims().get("realm_access");
        if (realmAccess instanceof Map<?, ?> map && map.get("roles") instanceof Collection<?> roles) {
            return String.join(",", roles.stream().map(Object::toString).toList());
        }
        return "";
    }

    private static String str(String v) {
        return v == null ? "" : v;
    }

    @Override
    public int getOrder() {
        // run after Spring Security's authentication filter has populated the context
        return Ordered.LOWEST_PRECEDENCE - 100;
    }
}
