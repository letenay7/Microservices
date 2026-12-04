package org.example.auth.service;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JwtServiceTests {

    private static final String SECRET = Base64.getEncoder().encodeToString(
            "jwt-service-test-secret-with-at-least-32-bytes".getBytes(StandardCharsets.UTF_8));
    private static final SecretKey SECRET_KEY = Keys.hmacShaKeyFor(Base64.getDecoder().decode(SECRET));

    private final JwtService jwtService = new JwtService(SECRET);

    @Test
    void shouldExtractRolesFromCollectionClaim() {
        String token = createToken(List.of("USER", "ADMIN"), true);

        assertEquals(Set.of("USER", "ADMIN"), jwtService.extractRoles(token));
    }

    @Test
    void shouldReturnEmptySetWhenRoleClaimIsMissing() {
        String token = createToken(null, false);

        assertEquals(Set.of(), jwtService.extractRoles(token));
    }

    @Test
    void shouldReturnEmptySetWhenRoleClaimIsNotACollection() {
        String token = createToken("ADMIN", true);

        assertEquals(Set.of(), jwtService.extractRoles(token));
    }

    @Test
    void shouldReturnEmptySetWhenRoleCollectionContainsNonStringValue() {
        String token = createToken(List.of("ADMIN", 1), true);

        assertEquals(Set.of(), jwtService.extractRoles(token));
    }

    private String createToken(Object roleClaim, boolean includeRoleClaim) {
        long now = System.currentTimeMillis();
        var tokenBuilder = Jwts.builder()
                .subject("test-user")
                .issuedAt(new Date(now))
                .expiration(new Date(now + 60_000));
        if (includeRoleClaim) {
            tokenBuilder.claim("role", roleClaim);
        }
        return tokenBuilder.signWith(SECRET_KEY).compact();
    }
}