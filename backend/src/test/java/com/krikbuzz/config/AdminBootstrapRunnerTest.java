package com.krikbuzz.config;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.krikbuzz.entity.Role;
import com.krikbuzz.entity.User;
import com.krikbuzz.repository.UserRepository;

class AdminBootstrapRunnerTest {

	@Test
	void bootstrapsAdminOnlyWhenConfigurationIsCompleteAndEmailIsAbsent() {
		UserRepository repository = org.mockito.Mockito.mock(UserRepository.class);
		when(repository.existsByEmail("admin@example.com")).thenReturn(false);
		BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
		AdminBootstrapRunner runner = new AdminBootstrapRunner(
			repository,
			encoder,
			"admin@example.com",
			"secure-admin-password",
			"Administrator"
		);

		runner.run(null);

		ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
		verify(repository).saveAndFlush(captor.capture());
		assertThat(captor.getValue().getRole()).isEqualTo(Role.ADMIN);
		assertThat(encoder.matches("secure-admin-password", captor.getValue().getPassword())).isTrue();
	}

	@Test
	void doesNotReplaceAnExistingAccount() {
		UserRepository repository = org.mockito.Mockito.mock(UserRepository.class);
		when(repository.existsByEmail("admin@example.com")).thenReturn(true);
		AdminBootstrapRunner runner = new AdminBootstrapRunner(
			repository,
			new BCryptPasswordEncoder(),
			"admin@example.com",
			"secure-admin-password",
			"Administrator"
		);

		runner.run(null);

		verify(repository, never()).saveAndFlush(any());
	}

	@Test
	void rejectsPartialOrWeakBootstrapConfiguration() {
		UserRepository repository = org.mockito.Mockito.mock(UserRepository.class);

		assertThatThrownBy(() -> new AdminBootstrapRunner(
			repository,
			new BCryptPasswordEncoder(),
			"admin@example.com",
			"",
			"Administrator"
		).run(null)).isInstanceOf(IllegalStateException.class);

		assertThatThrownBy(() -> new AdminBootstrapRunner(
			repository,
			new BCryptPasswordEncoder(),
			"admin@example.com",
			"short",
			"Administrator"
		).run(null)).isInstanceOf(IllegalStateException.class);
	}
}
