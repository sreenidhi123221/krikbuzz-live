package com.krikbuzz.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.krikbuzz.entity.Role;
import com.krikbuzz.entity.User;
import io.jsonwebtoken.ExpiredJwtException;

class JwtServiceTest {

	private final JwtService jwtService = new JwtService(
		"test-only-secret-key-that-is-at-least-32-bytes-long",
		3600000
	);

	@Test
	void generatedTokenContainsIdentityAndRoleAndCanBeValidated() {
		User user = new User();
		user.setName("Cricket Fan");
		user.setEmail("fan@example.com");
		user.setPassword("encoded");
		user.setRole(Role.FAN);

		String token = jwtService.generateToken(user);

		assertThat(token).isNotBlank();
		assertThat(jwtService.getEmail(token)).isEqualTo("fan@example.com");
		assertThat(jwtService.parseAndValidateToken(token).get("role")).isEqualTo("FAN");
	}

	@Test
	void expiredTokenIsRejected() {
		JwtService shortLivedService = new JwtService(
			"test-only-secret-key-that-is-at-least-32-bytes-long",
			1
		);
		User user = new User();
		user.setEmail("fan@example.com");
		user.setRole(Role.FAN);

		String token = shortLivedService.generateToken(user);

		try {
			Thread.sleep(10);
		} catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			throw new AssertionError(exception);
		}

		assertThatThrownBy(() -> shortLivedService.parseAndValidateToken(token))
			.isInstanceOf(ExpiredJwtException.class);
	}

	@Test
	void invalidSignatureIsRejected() {
		JwtService otherService = new JwtService(
			"different-test-secret-key-that-is-at-least-32-bytes",
			3600000
		);
		User user = new User();
		user.setEmail("fan@example.com");
		user.setRole(Role.FAN);
		String token = jwtService.generateToken(user);

		assertThatThrownBy(() -> otherService.parseAndValidateToken(token))
			.isInstanceOf(RuntimeException.class);
	}
}
