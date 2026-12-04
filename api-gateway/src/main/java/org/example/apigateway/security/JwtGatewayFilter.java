package org.example.apigateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.util.Collection;
import java.util.Set;

@Component
public class JwtGatewayFilter implements GlobalFilter, Ordered {
    private static final Logger log = LoggerFactory.getLogger(JwtGatewayFilter.class);

    static final String USERNAME_HEADER = "X-Auth-Username";

    private static final Set<String> PUBLIC_PATHS = Set.of(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/refresh-token",
            "/api/auth/logout");

    private final SecretKey key;

    public JwtGatewayFilter(@Value("${jwt.secret}") String jwtSecret) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret));
    }

    @Override
    public int getOrder() {
        return -100;
    }

    @Override
    @NullMarked
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // Never trust a client-supplied identity header, on any route
        ServerHttpRequest sanitized = exchange.getRequest().mutate()
                .headers(headers -> headers.remove(USERNAME_HEADER))
                .build();

        if (PUBLIC_PATHS.contains(exchange.getRequest().getURI().getPath())) {
            return chain.filter(exchange.mutate().request(sanitized).build());
        }

        String authorization = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return unauthorized(exchange);
        }

        String username;
        Claims claims;
        try {
            claims = Jwts.parser().verifyWith(key).build()
                    .parseSignedClaims(authorization.substring(7))
                    .getPayload();
            username = claims.getSubject();
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("Rejected JWT: {}", e.getClass().getSimpleName());   // the token itself is never logged
            return unauthorized(exchange);
        }

        // A correctly signed token without a subject must not become a request without an identity
        if (username == null || username.isBlank()) {
            return unauthorized(exchange);
        }

        if (isProductMutation(exchange) && !hasAdminRole(claims)) {
            return forbidden(exchange);
        }

        ServerHttpRequest authenticated = sanitized.mutate()
                .headers(headers -> headers.set(USERNAME_HEADER, username))
                .build();
        return chain.filter(exchange.mutate().request(authenticated).build());
    }

    private boolean isProductMutation(ServerWebExchange exchange) {
        String path = exchange.getRequest().getURI().getPath();
        boolean productPath = path.equals("/api/products") || path.startsWith("/api/products/");
        HttpMethod method = exchange.getRequest().getMethod();
        return productPath && (HttpMethod.POST.equals(method)
                || HttpMethod.PUT.equals(method)
                || HttpMethod.DELETE.equals(method));
    }

    private boolean hasAdminRole(Claims claims) {
        Object roleClaim = claims.get("role");
        if (!(roleClaim instanceof Collection<?> roleValues)) {
            return false;
        }

        boolean hasAdminRole = false;
        for (Object roleValue : roleValues) {
            if (!(roleValue instanceof String role) || role.isBlank()) {
                return false;
            }
            hasAdminRole |= "ADMIN".equals(role);
        }
        return hasAdminRole;
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        return exchange.getResponse().setComplete();
    }

    private Mono<Void> forbidden(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
        return exchange.getResponse().setComplete();
    }
}