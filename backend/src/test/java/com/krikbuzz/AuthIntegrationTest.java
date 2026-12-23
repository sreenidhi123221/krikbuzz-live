package com.krikbuzz;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.krikbuzz.repository.UserRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.MatchStatus;
import com.krikbuzz.entity.Role;
import com.krikbuzz.entity.User;
import com.krikbuzz.service.MatchSimulatorService;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@SpringBootTest
@Transactional
class AuthIntegrationTest {

	@Autowired
	private WebApplicationContext applicationContext;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private MatchRepository matchRepository;

	@MockitoBean
	private MatchSimulatorService matchSimulatorService;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(applicationContext)
			.apply(springSecurity())
			.build();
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

	@Test
	void bearerRoleAuthorizationControlsSimulationEndpoint() throws Exception {
		Match match = new Match();
		match.setTeamA("India");
		match.setTeamB("Australia");
		match.setStatus(MatchStatus.LIVE);
		match.setCurrentInnings(1);
		match.setTotalRuns(0);
		match.setTotalWickets(0);
		match.setLegalBallsBowled(0);
		match = matchRepository.saveAndFlush(match);

		mockMvc.perform(post("/api/auth/signup")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"email":"fan-token@example.com","password":"securePassword","name":"Fan"}
					"""))
			.andExpect(status().isCreated());

		String fanToken = loginAndGetToken("fan-token@example.com", "securePassword");

		mockMvc.perform(post("/api/matches/" + match.getId() + "/simulate")
				.header("Authorization", "Bearer " + fanToken))
			.andExpect(status().isForbidden());

		BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
		User admin = new User();
		admin.setName("Administrator");
		admin.setEmail("admin-token@example.com");
		admin.setPassword(encoder.encode("secure-admin-password"));
		admin.setRole(Role.ADMIN);
		userRepository.saveAndFlush(admin);

		String adminToken = loginAndGetToken("admin-token@example.com", "secure-admin-password");

		mockMvc.perform(post("/api/matches/" + match.getId() + "/simulate")
				.header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk());

		mockMvc.perform(post("/api/matches/" + match.getId() + "/simulate"))
			.andExpect(status().isUnauthorized());
	}

	private String loginAndGetToken(String email, String password) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"email":"%s","password":"%s"}
					""".formatted(email, password)))
			.andExpect(status().isOk())
			.andReturn();

		Matcher matcher = Pattern.compile("\"token\":\"([^\"]+)\"")
			.matcher(result.getResponse().getContentAsString());
		if (!matcher.find()) {
			throw new IllegalStateException("Login response did not contain a JWT");
		}
		return matcher.group(1);
	}
}
