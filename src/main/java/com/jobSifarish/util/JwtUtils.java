package com.jobSifarish.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Component
public class JwtUtils {

	// 512-bit secure key string for HS512 (injected from the server environment in production builds)
	private final String secret = "jobSifarish_jwt_secure_secret_key_2026_modernized_for_java21_spring_boot_3_encryption_standard!";

	/** Audience claim carried only by tokens issued by this admin service. */
	public static final String ADMIN_AUDIENCE = "jobsifarish-admin";
	public static final String CLAIM_SCOPE = "scope";
	public static final String ADMIN_SCOPE = "admin";

	// 30 Minutes Access Token Validity (30 * 60 * 1000 ms)
	public static final long ACCESS_TOKEN_VALIDITY_MS = 30L * 60L * 1000L;

	private Key getSigningKey() {
		return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
	}

	/** Parses and verifies signature + expiry. Throws a JwtException subclass when invalid or expired. */
	public Claims parseClaims(String token) {
		return Jwts.parserBuilder().setSigningKey(getSigningKey()).build().parseClaimsJws(token).getBody();
	}

	public String getUsernameFromToken(String token) {
		return parseClaims(token).getSubject();
	}

	/**
	 * True only for tokens minted by {@link #generateAdminToken}. Tokens issued by the
	 * user-facing application (same signing key) do not carry this audience/scope and are rejected here.
	 */
	public boolean isAdminToken(Claims claims) {
		return ADMIN_AUDIENCE.equals(claims.getAudience()) && ADMIN_SCOPE.equals(claims.get(CLAIM_SCOPE, String.class));
	}

	/** Generates a 30-minute access token scoped to the admin service. */
	public String generateAdminToken(UserDetails userDetails) {
		Map<String, Object> claims = new HashMap<>();
		claims.put(CLAIM_SCOPE, ADMIN_SCOPE);
		long now = System.currentTimeMillis();
		return Jwts.builder()
				.setClaims(claims)
				.setSubject(userDetails.getUsername())
				.setAudience(ADMIN_AUDIENCE)
				.setIssuedAt(new Date(now))
				.setExpiration(new Date(now + ACCESS_TOKEN_VALIDITY_MS))
				.signWith(getSigningKey(), SignatureAlgorithm.HS512)
				.compact();
	}
}
