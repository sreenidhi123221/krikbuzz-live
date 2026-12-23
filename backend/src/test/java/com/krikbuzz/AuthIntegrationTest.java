package com.krikbuzz;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.krikbuzz.repository.UserRepository;

@SpringBootTest
@Transactional
class AuthIntegrationTest {

	@Autowired
	private WebApplicationContext applicationContext;

	@Autowired
	private UserRepository userRepository;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(applicationContext).build();
		userRepository.deleteAll();
	}

	@Test
	void signupLoginDuplicateAndProtectedEndpointBehavior() throws Exception {
		mockMvc.perform(post("/api/auth/signup")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"email":"fan@example.com","password":"securePassword","name":"Cricket Fan","role":"ADMIN"}
					"""))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.token", not(is(""))))
			.andExpect(jsonPath("$.user.id").exists())
			.andExpect(jsonPath("$.user.name").value("Cricket Fan"))
			.andExpect(jsonPath("$.user.email").value("fan@example.com"))
			.andExpect(jsonPath("$.user.role").value("FAN"))
			.andExpect(jsonPath("$.user.password").doesNotExist());

		mockMvc.perform(post("/api/auth/signup")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"email":"fan@example.com","password":"securePassword","name":"Cricket Fan"}
					"""))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error").exists());

		mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"email":"fan@example.com","password":"securePassword"}
					"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.token", not(is(""))))
			.andExpect(jsonPath("$.user.role").value("FAN"));

		mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"email":"fan@example.com","password":"wrongPassword"}
					"""))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error").value("Incorrect email or password"));

		mockMvc.perform(get("/api/health"))
			.andExpect(status().isOk());

		mockMvc.perform(get("/api/matches"))
			.andExpect(status().isOk());
	}

	@Test
	void invalidSignupFieldsAreRejected() throws Exception {
		mockMvc.perform(post("/api/auth/signup")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"email":"not-an-email","password":"short","name":""}
					"""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error").exists());
	}
}
