package com.krikbuzz;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.MatchStatus;
import com.krikbuzz.entity.Prediction;
import com.krikbuzz.entity.PredictionBucket;
import com.krikbuzz.entity.PredictionStatus;
import com.krikbuzz.entity.Role;
import com.krikbuzz.entity.User;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.repository.PredictionRepository;
import com.krikbuzz.repository.UserRepository;

@SpringBootTest
@Transactional
class LeaderboardIntegrationTest {

	@Autowired private WebApplicationContext applicationContext;
	@Autowired private MatchRepository matchRepository;
	@Autowired private PredictionRepository predictionRepository;
	@Autowired private UserRepository userRepository;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(applicationContext)
			.apply(springSecurity())
			.build();
		predictionRepository.deleteAll();
		matchRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	void leaderboardIsAuthenticatedAndValidatesTheMatch() throws Exception {
		mockMvc.perform(get("/api/matches/1/leaderboard"))
			.andExpect(status().isUnauthorized());

		String token = signupAndLogin();

		mockMvc.perform(get("/api/matches/999999/leaderboard")
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error").value("Match not found"));
	}

	@Test
	void leaderboardAggregatesScoresTiesAndPendingPredictions() throws Exception {
		String token = signupAndLogin();
		Match match = createMatch();
		User alice = createUser("Alice", "alice-leaderboard@example.com");
		User bob = createUser("Bob", "bob-leaderboard@example.com");
		User cara = createUser("Cara", "cara-leaderboard@example.com");
		User dana = createUser("Dana", "dana-leaderboard@example.com");

		createPrediction(alice, match, PredictionStatus.SCORED, 20);
		createPrediction(bob, match, PredictionStatus.SCORED, 10);
		createPrediction(cara, match, PredictionStatus.SCORED, 10);
		createPrediction(dana, match, PredictionStatus.PENDING, 0);

		mockMvc.perform(get("/api/matches/" + match.getId() + "/leaderboard")
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0].rank").value(1))
			.andExpect(jsonPath("$[0].displayName").value("Alice"))
			.andExpect(jsonPath("$[0].totalPoints").value(20))
			.andExpect(jsonPath("$[0].scoredPredictions").value(1))
			.andExpect(jsonPath("$[1].rank").value(2))
			.andExpect(jsonPath("$[1].displayName").value("Bob"))
			.andExpect(jsonPath("$[1].totalPoints").value(10))
			.andExpect(jsonPath("$[1].scoredPredictions").value(1))
			.andExpect(jsonPath("$[2].rank").value(2))
			.andExpect(jsonPath("$[2].displayName").value("Cara"))
			.andExpect(jsonPath("$[2].totalPoints").value(10))
			.andExpect(jsonPath("$[2].scoredPredictions").value(1))
			.andExpect(jsonPath("$[3].rank").value(4))
			.andExpect(jsonPath("$[3].displayName").value("Dana"))
			.andExpect(jsonPath("$[3].totalPoints").value(0))
			.andExpect(jsonPath("$[3].scoredPredictions").value(0));
	}

	@Test
	void leaderboardReturnsEmptyArrayWhenMatchHasNoPredictions() throws Exception {
		String token = signupAndLogin();
		Match match = createMatch();

		mockMvc.perform(get("/api/matches/" + match.getId() + "/leaderboard")
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$").isArray())
			.andExpect(jsonPath("$.length()").value(0));
	}

	private Match createMatch() {
		Match match = new Match();
		match.setTeamA("India");
		match.setTeamB("Australia");
		match.setStatus(MatchStatus.LIVE);
		match.setCurrentInnings(1);
		match.setTotalRuns(0);
		match.setTotalWickets(0);
		match.setLegalBallsBowled(0);
		return matchRepository.saveAndFlush(match);
	}

	private User createUser(String name, String email) {
		User user = new User();
		user.setName(name);
		user.setEmail(email);
		user.setPassword("$2a$10$test-only-not-used-for-authentication");
		user.setRole(Role.FAN);
		return userRepository.saveAndFlush(user);
	}

	private void createPrediction(
		User user,
		Match match,
		PredictionStatus status,
		int points
	) {
		Prediction prediction = new Prediction();
		prediction.setUser(user);
		prediction.setMatch(match);
		prediction.setInnings(1);
		prediction.setOverNumber((int) (predictionRepository.count() + 1));
		prediction.setBucket(PredictionBucket.SIX_TO_TEN);
		prediction.setStatus(status);
		prediction.setPoints(points);
		predictionRepository.saveAndFlush(prediction);
	}

	private String signupAndLogin() throws Exception {
		String email = "leaderboard-" + System.nanoTime() + "@example.com";
		mockMvc.perform(post("/api/auth/signup")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"email":"%s","password":"securePassword","name":"Leaderboard User"}
					""".formatted(email)))
			.andExpect(status().isCreated());

		MvcResult result = mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"email":"%s","password":"securePassword"}
					""".formatted(email)))
			.andExpect(status().isOk())
			.andReturn();

		Matcher matcher = Pattern.compile("\"token\":\"([^\"]+)\"")
			.matcher(result.getResponse().getContentAsString());
		if (!matcher.find()) {
			throw new IllegalStateException("JWT missing from login response");
		}
		return matcher.group(1);
	}
}
