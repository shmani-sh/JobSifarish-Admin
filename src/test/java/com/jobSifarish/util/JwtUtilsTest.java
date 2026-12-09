package com.jobSifarish.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class JwtUtilsTest {

    private static final String VALID_ADMIN_SECRET =
            "unit_test_admin_hs512_signing_secret_with_more_than_sixty_four_bytes_987654!";
    private static final String FOREIGN_SECRET =
            "different_user_app_hs512_signing_secret_with_more_than_sixty_four_bytes_123!";

    @Test
    @DisplayName("Valid 64+ byte secret generates admin-scoped JWT and verifies claims")
    void testValidAdminSecret() {
        JwtUtils jwtUtils = new JwtUtils(VALID_ADMIN_SECRET);
        UserDetails admin = new User("admin@test.local", "pw", Collections.emptyList());

        String token = jwtUtils.generateAdminToken(admin);
        Claims claims = jwtUtils.parseClaims(token);

        assertEquals("admin@test.local", claims.getSubject());
        assertTrue(jwtUtils.isAdminToken(claims));
        assertEquals(0L, jwtUtils.getTokenVersion(claims));
    }

    @Test
    @DisplayName("Custom tokenVersion claim is encoded and parsed back cleanly")
    void testTokenVersionClaim() {
        JwtUtils jwtUtils = new JwtUtils(VALID_ADMIN_SECRET);
        UserDetails admin = new User("staff@test.local", "pw", Collections.emptyList());

        String token = jwtUtils.generateAdminToken(admin, 7L);
        Claims claims = jwtUtils.parseClaims(token);

        assertEquals(7L, jwtUtils.getTokenVersion(claims));
    }

    @Test
    @DisplayName("Blank secret fails fast on startup validation")
    void testBlankSecretFailsFast() {
        JwtUtils blankUtils = new JwtUtils("");
        IllegalStateException ex = assertThrows(IllegalStateException.class, blankUtils::validateConfiguredSecret);
        assertTrue(ex.getMessage().contains("ADMIN_JWT_SECRET"));
    }

    @Test
    @DisplayName("Weak secret (< 64 bytes) is rejected for HS512")
    void testShortSecretRejected() {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> new JwtUtils("short_admin_key"));
        assertTrue(ex.getMessage().contains("64 bytes"));
    }

    @Test
    @DisplayName("Token signed by user app key is rejected with SignatureException")
    void testCrossServiceKeyRejected() {
        JwtUtils adminJwtUtils = new JwtUtils(VALID_ADMIN_SECRET);
        String foreignToken = Jwts.builder()
                .setSubject("admin@test.local")
                .setAudience(JwtUtils.ADMIN_AUDIENCE)
                .claim(JwtUtils.CLAIM_SCOPE, JwtUtils.ADMIN_SCOPE)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(FOREIGN_SECRET.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS512)
                .compact();

        assertThrows(SignatureException.class, () -> adminJwtUtils.parseClaims(foreignToken));
    }
}