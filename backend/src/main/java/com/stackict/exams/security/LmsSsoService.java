package com.stackict.exams.security;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.crypto.SecretKey;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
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

    private static final Logger log = LoggerFactory.getLogger(LmsSsoService.class);

    public record Identity(String email, String name, Integer grade) {}

    private final SecretKey key;
    /** jti -> expiry millis; blocks replaying a pass within its lifetime. */
    private final Map<String, Long> used = new ConcurrentHashMap<>();

    public LmsSsoService(@Value("${app.sso.secret:}") String secret) {
        String s = secret == null ? "" : secret.trim(); // a pasted value often carries a trailing space/newline
        this.key = s.length() >= 32 ? Keys.hmacShaKeyFor(s.getBytes(StandardCharsets.UTF_8)) : null;
    }

    public Identity verify(String token) {
        if (key == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Single sign-on is not configured");
        }
        Claims c;
        try {
            c = Jwts.parser().verifyWith(key)
                    .requireIssuer("stack-ict-lms").requireAudience("stack-exams")
                    .clockSkewSeconds(30) // the two servers' clocks may differ a little
                    .build().parseSignedClaims(token).getPayload();
        } catch (ExpiredJwtException e) {
            log.warn("SSO pass rejected: expired (the portal probably took too long to wake up)");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "This sign-in link has expired. Go back to the LMS and click Exams again.");
        } catch (JwtException | IllegalArgumentException e) {
            // signature mismatch (the two sites hold different APP_SSO_SECRET values), wrong issuer/audience, or garbage
            log.warn("SSO pass rejected: {} - check that APP_SSO_SECRET is identical on the LMS and here", e.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "We couldn't verify this sign-in. Please sign in with your password and tell your teacher.");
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
