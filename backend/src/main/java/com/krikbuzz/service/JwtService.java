package com.krikbuzz.service;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.krikbuzz.entity.User;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@Service
public class JwtService {

	private final SecretKey signingKey;
	private final long expirationMs;

	public JwtService(
		@Value("${jwt.secret}") String secret,
		@Value("${jwt.expiration-ms:86400000}") long expirationMs
	) {
		if (secret == null || secret.isBlank()) {
			throw new IllegalStateException("JWT_SECRET must be configured");
		}
		byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
		if (secretBytes.length < 32) {
			throw new IllegalStateException("JWT_SECRET must contain at least 32 bytes");
		}
		if (expirationMs <= 0) {
			throw new IllegalStateException("JWT expiration must be greater than zero");
		}
		this.signingKey = Keys.hmacShaKeyFor(secretBytes);
		this.expirationMs = expirationMs;
	}

	public String generateToken(User user) {
		Date now = new Date();
		return Jwts.builder()
			.subject(user.getEmail())
			.claim("role", user.getRole().name())
			.issuedAt(now)
			.expiration(new Date(now.getTime() + expirationMs))
			.signWith(signingKey)
			.compact();
	}

	public Claims parseAndValidateToken(String token) {
		return Jwts.parser()
			.verifyWith(signingKey)
			.build()
			.parseSignedClaims(token)
			.getPayload();
	}

	public String getEmail(String token) {
		return parseAndValidateToken(token).getSubject();
	}
}
