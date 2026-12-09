package com.jobSifarish.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Component
public class JwtUtils {

	public static final int MIN_SECRET_BYTES = 64;

	/** Audience claim carried only by tokens issued by this admin service. */
	public static final String ADMIN_AUDIENCE = "jobsifarish-admin";
	public static final String CLAIM_SCOPE = "scope";
	public static final String ADMIN_SCOPE = "admin";
	public static final String CLAIM_TOKEN_VERSION = "tv";

	// 30 Minutes Access Token Validity (30 * 60 * 1000 ms)
	public static final long ACCESS_TOKEN_VALIDITY_MS = 30L * 60L * 1000L;

	private String secret;
	private SecretKey signingKey;

	public JwtUtils() {
	}

	public JwtUtils(String secret) {
		setSecret(secret);
	}

	@Value("${jwt.secret:}")
	public void setSecret(String secret) {
		this.secret = (secret == null) ? "" : secret.trim();
		if (this.secret.isEmpty()) {
			this.signingKey = null;
			return;
		}
		byte[] keyBytes = this.secret.getBytes(StandardCharsets.UTF_8);
		if (keyBytes.length < MIN_SECRET_BYTES) {
			throw new IllegalStateException(
					"Admin JWT signing secret (jwt.secret / ADMIN_JWT_SECRET) must be at least " + MIN_SECRET_BYTES + " bytes (512 bits) for HS512.");
		}
		this.signingKey = Keys.hmacShaKeyFor(keyBytes);
	}

	@PostConstruct
	void validateConfiguredSecret() {
		getSigningKey();
	}

	private Key getSigningKey() {
		if (this.signingKey == null) {
			throw new IllegalStateException(
					"Admin JWT signing secret is not configured. Set ADMIN_JWT_SECRET environment variable (minimum 64 bytes).");
		}
		return this.signingKey;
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
	 * user-facing application are rejected both by independent signing secret and by audience/scope.
	 */
	public boolean isAdminToken(Claims claims) {
		return ADMIN_AUDIENCE.equals(claims.getAudience()) && ADMIN_SCOPE.equals(claims.get(CLAIM_SCOPE, String.class));
	}

	public Long getTokenVersion(Claims claims) {
		Number val = claims.get(CLAIM_TOKEN_VERSION, Number.class);
		return val != null ? val.longValue() : null;
	}

	/** Generates a 30-minute access token scoped to the admin service with token version 0. */
	public String generateAdminToken(UserDetails userDetails) {
		return generateAdminToken(userDetails, 0L);
	}

	/** Generates a 30-minute access token bound to the admin's current {@code tokenVersion}. */
	public String generateAdminToken(UserDetails userDetails, long tokenVersion) {
		Map<String, Object> claims = new HashMap<>();
		claims.put(CLAIM_SCOPE, ADMIN_SCOPE);
		claims.put(CLAIM_TOKEN_VERSION, tokenVersion);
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