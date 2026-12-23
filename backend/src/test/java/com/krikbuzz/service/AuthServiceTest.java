package com.krikbuzz.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.krikbuzz.dto.LoginRequest;
import com.krikbuzz.dto.SignupRequest;
import com.krikbuzz.entity.Role;
import com.krikbuzz.entity.User;
import com.krikbuzz.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

	@Mock
	private UserRepository userRepository;

	private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
	private final JwtService jwtService = new JwtService(
		"test-only-secret-key-that-is-at-least-32-bytes-long",
		3600000
	);

	@Test
	void signupHashesPasswordAndDefaultsToFan() {
		when(userRepository.existsByEmail("fan@example.com")).thenReturn(false);
		when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
		AuthService authService = new AuthService(userRepository, passwordEncoder, jwtService);

		var response = authService.signup(new SignupRequest(
			"fan@example.com",
			"securePassword",
			"Cricket Fan"
		));

		assertThat(response.user().role()).isEqualTo(Role.FAN);
		assertThat(response.token()).isNotBlank();
		assertThat(passwordEncoder.matches("securePassword", findSavedUser().getPassword())).isTrue();
	}

	@Test
	void duplicateEmailIsRejected() {
		when(userRepository.existsByEmail("fan@example.com")).thenReturn(true);
		AuthService authService = new AuthService(userRepository, passwordEncoder, jwtService);

		assertThatThrownBy(() -> authService.signup(new SignupRequest(
			"fan@example.com",
			"securePassword",
			"Cricket Fan"
		))).isInstanceOf(AuthService.DuplicateEmailException.class);
	}

	@Test
	void incorrectPasswordIsRejected() {
		User user = new User();
		user.setName("Cricket Fan");
		user.setEmail("fan@example.com");
		user.setPassword(passwordEncoder.encode("securePassword"));
		user.setRole(Role.FAN);
		when(userRepository.findByEmail("fan@example.com")).thenReturn(Optional.of(user));
		AuthService authService = new AuthService(userRepository, passwordEncoder, jwtService);

		assertThatThrownBy(() -> authService.login(new LoginRequest(
			"fan@example.com",
			"wrongPassword"
		))).isInstanceOf(AuthService.InvalidCredentialsException.class);
	}

	private User findSavedUser() {
		org.mockito.ArgumentCaptor<User> captor = org.mockito.ArgumentCaptor.forClass(User.class);
		org.mockito.Mockito.verify(userRepository).saveAndFlush(captor.capture());
		return captor.getValue();
	}
}
