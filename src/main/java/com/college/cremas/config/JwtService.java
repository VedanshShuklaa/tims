package com.college.cremas.config;

import com.college.cremas.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

/** Issues and checks login tokens. The token is signed, not encrypted, so it only carries the id, username and role. */
@Component
public class JwtService {

    public record AuthUser(long id, String username, User.Role role) {}

    private final SecretKey key;
    private final Duration lifetime;

    public JwtService(@Value("${jwt.secret}") String secret, @Value("${jwt.expiration-minutes}") long minutes) {
        // Throws at startup if the secret is shorter than 32 bytes.
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.lifetime = Duration.ofMinutes(minutes);
    }

    public String issue(User user) {
        Instant now = Instant.now();
        return Jwts.builder()
            .setSubject(user.getId().toString())
            .claim("username", user.getUsername())
            .claim("role", user.getRole().name())
            .setIssuedAt(Date.from(now))
            .setExpiration(Date.from(now.plus(lifetime)))
            .signWith(key)
            .compact();
    }

    /** Empty when the token is malformed, expired, unsigned or signed with another key. */
    public Optional<AuthUser> verify(String token) {
        try {
            Claims c = Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(token).getBody();
            return Optional.of(new AuthUser(Long.parseLong(c.getSubject()), c.get("username", String.class),
                User.Role.valueOf(c.get("role", String.class))));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
