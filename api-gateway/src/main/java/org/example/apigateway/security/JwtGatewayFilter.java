package org.example.apigateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.util.Collection;
import java.util.Map;
import java.util.Set;

@Slf4j
@Component
public class JwtGatewayFilter implements GlobalFilter, Ordered {

    static final String USERNAME_HEADER = "X-Auth-Username";

    private static final Set<String> PUBLIC_PATHS = Set.of(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/refresh-token",
            "/api/auth/logout");
    private static final ParameterizedTypeReference<Map<String, Object>> USER_RESPONSE_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final SecretKey key;
    private final WebClient authServiceClient;

    private enum RoleCheckResult {
        ALLOWED,
        DENIED,
        UNAVAILABLE
    }

    public JwtGatewayFilter(@Value("${jwt.secret}") String jwtSecret,
                            @Value("${AUTH_SERVICE_URL}") String authServiceUrl,
                            WebClient.Builder webClientBuilder) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret));
        this.authServiceClient = webClientBuilder.clone().baseUrl(authServiceUrl).build();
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

        String authorization = exchange
                .getRequest()
                .getHeaders()
                .getFirst(HttpHeaders.AUTHORIZATION);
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
            log.debug("Rejected JWT: {}", e.getClass().getSimpleName());
            return unauthorized(exchange);
        }

        // A correctly signed token without a subject must not become a request without an identity
        if (username == null || username.isBlank()) {
            return unauthorized(exchange);
        }

        if (isProductMutation(exchange)) {
            return checkCurrentAdminRole(username, authorization)
                    .flatMap(result -> switch (result) {
                        case ALLOWED -> forward(exchange, chain, sanitized, username);
                        case DENIED -> forbidden(exchange);
                        case UNAVAILABLE -> serviceUnavailable(exchange);
                    });
        }

        return forward(exchange, chain, sanitized, username);
    }

    private Mono<Void> forward(ServerWebExchange exchange, GatewayFilterChain chain,
                               ServerHttpRequest sanitized, String username) {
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

    private Mono<RoleCheckResult> checkCurrentAdminRole(String username, String authorization) {
        return authServiceClient.get()
                .uri("/api/user/{username}", username)
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .retrieve()
                .bodyToMono(USER_RESPONSE_TYPE)
                .map(user -> hasAdminRole(user, username)
                        ? RoleCheckResult.ALLOWED : RoleCheckResult.DENIED)
                .defaultIfEmpty(RoleCheckResult.DENIED)
                .onErrorResume(error -> {
                    log.warn("Current role lookup failed: {}", error.getClass().getSimpleName());
                    return Mono.just(RoleCheckResult.UNAVAILABLE);
                });
    }

    private boolean hasAdminRole(Map<String, Object> user, String username) {
        if (!username.equals(user.get("username"))) {
            return false;
        }

        Object roleClaim = user.get("roles");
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

    private Mono<Void> serviceUnavailable(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.SERVICE_UNAVAILABLE);
        return exchange.getResponse().setComplete();
    }
}