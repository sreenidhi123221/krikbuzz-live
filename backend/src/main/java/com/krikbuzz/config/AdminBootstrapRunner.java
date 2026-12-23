package com.krikbuzz.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.krikbuzz.entity.Role;
import com.krikbuzz.entity.User;
import com.krikbuzz.repository.UserRepository;

@Component
public class AdminBootstrapRunner implements ApplicationRunner {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final String email;
	private final String password;
	private final String name;

	public AdminBootstrapRunner(
		UserRepository userRepository,
		PasswordEncoder passwordEncoder,
		@Value("${app.admin.bootstrap.email:}") String email,
		@Value("${app.admin.bootstrap.password:}") String password,
		@Value("${app.admin.bootstrap.name:Administrator}") String name
	) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.email = email;
		this.password = password;
		this.name = name;
	}

	@Override
	public void run(ApplicationArguments args) {
		boolean emailConfigured = email != null && !email.isBlank();
		boolean passwordConfigured = password != null && !password.isBlank();

		if (!emailConfigured && !passwordConfigured) {
			return;
		}
		if (!emailConfigured || !passwordConfigured) {
			throw new IllegalStateException(
				"ADMIN_BOOTSTRAP_EMAIL and ADMIN_BOOTSTRAP_PASSWORD must be set together"
			);
		}
		if (password.length() < 12) {
			throw new IllegalStateException(
				"ADMIN_BOOTSTRAP_PASSWORD must contain at least 12 characters"
			);
		}

		String normalizedEmail = email.trim().toLowerCase();
		if (userRepository.existsByEmail(normalizedEmail)) {
			return;
		}

		User admin = new User();
		admin.setName(name == null || name.isBlank() ? "Administrator" : name.trim());
		admin.setEmail(normalizedEmail);
		admin.setPassword(passwordEncoder.encode(password));
		admin.setRole(Role.ADMIN);
		userRepository.saveAndFlush(admin);
	}
}
