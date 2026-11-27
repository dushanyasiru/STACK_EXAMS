package com.stackict.exams.security;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Checks the short-lived hand-off pass the LMS issues when a student clicks "Exams".
 * The pass is signed with app.sso.secret, a secret shared only for this hand-off (it is neither
 * backend's login-token secret). Each pass can be used once, and only for 60 seconds.
 */
@Service
public class LmsSsoService {

    public record Identity(String email, String name, Integer grade) {}

    private final SecretKey key;
    /** jti -> expiry millis; blocks replaying a pass within its lifetime. */
    private final Map<String, Long> used = new ConcurrentHashMap<>();

    public LmsSsoService(@Value("${app.sso.secret:}") String secret) {
        this.key = secret.length() >= 32 ? Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)) : null;
    }

    public Identity verify(String token) {
        if (key == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Single sign-on is not configured");
        }
        Claims c;
        try {
            c = Jwts.parser().verifyWith(key)
                    .requireIssuer("stack-ict-lms").requireAudience("stack-exams")
                    .build().parseSignedClaims(token).getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "This sign-in link has expired. Go back to the LMS and click Exams again.");
        }
        long now = System.currentTimeMillis();
        used.values().removeIf(exp -> exp < now);
        String jti = c.getId();
        if (jti == null || used.putIfAbsent(jti, c.getExpiration().getTime()) != null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "This sign-in link was already used. Go back to the LMS and click Exams again.");
        }
        String email = c.getSubject() == null ? "" : c.getSubject().trim().toLowerCase();
        if (email.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid sign-in link");
        }
        Object g = c.get("grade");
        return new Identity(email, c.get("name", String.class), g == null ? null : ((Number) g).intValue());
    }
}
