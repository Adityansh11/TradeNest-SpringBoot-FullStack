package com.adityansh.tradenest.common;

import com.adityansh.tradenest.common.web.AuthUser;
import com.adityansh.tradenest.common.web.JwtService;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-that-is-long-enough-123456";

    @Test
    void roundTrip() {
        JwtService jwt = new JwtService(SECRET, 60);
        String t = jwt.issue(7L, "alice", "ADMIN", jwt.expiryFromNow());
        AuthUser u = jwt.parse(t);
        assertEquals(7L, u.id());
        assertEquals("alice", u.username());
        assertEquals("ADMIN", u.role());
    }

    @Test
    void rejectsExpiredTamperedAndForeignTokens() {
        JwtService jwt = new JwtService(SECRET, 60);
        String expired = jwt.issue(1L, "bob", "USER", Instant.now().minusSeconds(30));
        assertThrows(JwtException.class, () -> jwt.parse(expired));

        String good = jwt.issue(1L, "bob", "USER", jwt.expiryFromNow());
        assertThrows(JwtException.class, () -> jwt.parse(good.substring(0, good.length() - 3) + "abc"));

        JwtService other = new JwtService("another-secret-that-is-also-long-enough-999", 60);
        assertThrows(JwtException.class, () -> other.parse(good));
    }

    @Test
    void shortSecretIsRefused() {
        assertThrows(IllegalStateException.class, () -> new JwtService("short", 60));
    }
}
