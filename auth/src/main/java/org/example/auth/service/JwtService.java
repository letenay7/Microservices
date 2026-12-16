package org.example.auth.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Collection;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;

@Service
public class JwtService {
    private final SecretKey secretKey;

    @Value("${jwt.token-expiration-duration}")
    private long tokenExpirationDuration;

    public JwtService(@Value("${jwt.secret}") String jwtSecret) {
        this.secretKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret));
    }

    public String generateToken(String username, Set<String> roles) {
        long currentTime = System.currentTimeMillis();
        return Jwts.builder()
                .subject(username)
                .claim("roles", roles)
                .issuedAt(new Date(currentTime))
                .expiration(new Date(currentTime + tokenExpirationDuration))
                .signWith(secretKey)
                .compact();
    }
    private Jws<Claims> parseToken(String token) {
        return Jwts.parser().verifyWith(secretKey).build().parseSignedClaims(token);
    }

    public String extractUsername(String token) {
        Jws<Claims> claims = parseToken(token);
        return claims.getPayload().getSubject();
    }

    Set<String> extractRoles(String token) {
        Jws<Claims> claims = parseToken(token);
        Object roleClaim = claims.getPayload().get("role");
        if (!(roleClaim instanceof Collection<?> roleValues)) {
            return Set.of();
        }

        Set<String> roles = new HashSet<>();
        for (Object roleValue : roleValues) {
            if (!(roleValue instanceof String role) || role.isBlank()) {
                return Set.of();
            }
            roles.add(role);
        }
        return Set.copyOf(roles);
    }

    public boolean isTokenValid(String token, String username) {
        Jws<Claims> claimsJws = Jwts.parser().verifyWith(secretKey).build().parseSignedClaims(token);
        if (!claimsJws.getPayload().getSubject().equals(username)) {
            return false;
        }
        return !isTokenExpired(token);
    }

    public boolean isTokenExpired(String token) {
        Jws<Claims> claimsJws = Jwts.parser().verifyWith(secretKey).build().parseSignedClaims(token);
        return claimsJws.getPayload().getExpiration().before(new Date());
    }
}
