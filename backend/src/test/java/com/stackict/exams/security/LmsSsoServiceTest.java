package com.stackict.exams.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

class LmsSsoServiceTest {

    private static final String SECRET = "unit-test-sso-secret-0123456789-abcdefghij";
    private final LmsSsoService svc = new LmsSsoService(SECRET);

    private String pass(String secret, String issuer, String audience, long ttlMs, String jti) {
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        long now = System.currentTimeMillis();
        return Jwts.builder().issuer(issuer).audience().add(audience).and().subject(" Kasun@Example.com ")
                .claim("name", "Kasun W").claim("grade", 11).id(jti)
                .issuedAt(new Date(now - 1000)).expiration(new Date(now + ttlMs)).signWith(key).compact();
    }

    @Test
    void acceptsAValidPassAndNormalisesTheEmail() {
        var id = svc.verify(pass(SECRET, "stack-ict-lms", "stack-exams", 60_000, UUID.randomUUID().toString()));
        assertEquals("kasun@example.com", id.email());
        assertEquals("Kasun W", id.name());
        assertEquals(11, id.grade());
    }

    @Test
    void rejectsReplayExpiredWrongSecretIssuerAudienceAndGarbage() {
        String jti = UUID.randomUUID().toString();
        String ok = pass(SECRET, "stack-ict-lms", "stack-exams", 60_000, jti);
        svc.verify(ok);
        assertEquals(401, assertThrows(ResponseStatusException.class, () -> svc.verify(ok)).getStatusCode().value()); // replay
        for (String bad : new String[] {
                pass(SECRET, "stack-ict-lms", "stack-exams", -120_000, UUID.randomUUID().toString()),            // expired
                pass("another-secret-another-secret-another-secret", "stack-ict-lms", "stack-exams", 60_000, UUID.randomUUID().toString()),
                pass(SECRET, "someone-else", "stack-exams", 60_000, UUID.randomUUID().toString()),
                pass(SECRET, "stack-ict-lms", "other-app", 60_000, UUID.randomUUID().toString()),
                "not-a-token" }) {
            assertEquals(401, assertThrows(ResponseStatusException.class, () -> svc.verify(bad)).getStatusCode().value());
        }
    }

    @Test
    void ignoresWhitespaceAroundTheConfiguredSecretAndToleratesSmallClockDrift() {
        var padded = new LmsSsoService("  " + SECRET + " ");
        assertEquals("kasun@example.com",
                padded.verify(pass(SECRET, "stack-ict-lms", "stack-exams", -10_000, UUID.randomUUID().toString())).email());
    }

    @Test
    void isDisabledWithoutASecret() {
        assertEquals(503, assertThrows(ResponseStatusException.class,
                () -> new LmsSsoService("").verify("x")).getStatusCode().value());
    }
}
