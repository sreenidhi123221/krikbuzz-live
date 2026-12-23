package com.krikbuzz;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.repository.UserRepository;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@SpringBootTest
@Transactional
class PredictionIntegrationTest {

	@Autowired private WebApplicationContext applicationContext;
	@Autowired private MatchRepository matchRepository;
	@Autowired private UserRepository userRepository;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(applicationContext)
			.apply(springSecurity())
			.build();
		userRepository.deleteAll();
	}

	@Test
	void unauthenticatedAndUnknownMatchRequestsAreRejected() throws Exception {
		mockMvc.perform(post("/api/matches/1/predictions")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"innings":1,"over":1,"bucket":"6-10"}
					"""))
			.andExpect(status().isUnauthorized());

		String token = signupAndLogin();
		mockMvc.perform(post("/api/matches/999999/predictions")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"innings":1,"over":1,"bucket":"6-10"}
					"""))
			.andExpect(status().isNotFound());
	}

	@Test
	void validBucketsDuplicateAndLockedOverRules() throws Exception {
		Match match = createMatch(0);
		String token = signupAndLogin();

		String[] buckets = {"0-5", "6-10", "11+"};
		for (int i = 0; i < buckets.length; i++) {
			mockMvc.perform(post("/api/matches/" + match.getId() + "/predictions")
					.header("Authorization", "Bearer " + token)
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"innings":1,"over":%d,"bucket":"%s"}
						""".formatted(i + 1, buckets[i])))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.matchId").value(match.getId()))
				.andExpect(jsonPath("$.innings").value(1))
				.andExpect(jsonPath("$.over").value(i + 1))
				.andExpect(jsonPath("$.bucket").value(buckets[i]))
				.andExpect(jsonPath("$.status").value("PENDING"))
				.andExpect(jsonPath("$.submittedAt").exists());
		}

		mockMvc.perform(post("/api/matches/" + match.getId() + "/predictions")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"innings":1,"over":1,"bucket":"11+"}
					"""))
			.andExpect(status().isConflict());

		match.setLegalBallsBowled(6);
		matchRepository.saveAndFlush(match);
		mockMvc.perform(post("/api/matches/" + match.getId() + "/predictions")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"innings":1,"over":1,"bucket":"0-5"}
					"""))
			.andExpect(status().isBadRequest());
	}

	@Test
	void invalidBucketInningsAndOverAreRejected() throws Exception {
		Match match = createMatch(0);
		String token = signupAndLogin();

		mockMvc.perform(post("/api/matches/" + match.getId() + "/predictions")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"innings":3,"over":1,"bucket":"6-10"}
					"""))
			.andExpect(status().isBadRequest());

		mockMvc.perform(post("/api/matches/" + match.getId() + "/predictions")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"innings":1,"over":21,"bucket":"6-10"}
					"""))
			.andExpect(status().isBadRequest());

		mockMvc.perform(post("/api/matches/" + match.getId() + "/predictions")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"innings":1,"over":1,"bucket":"invalid"}
					"""))
			.andExpect(status().isBadRequest());
	}

	private Match createMatch(int legalBalls) {
		Match match = new Match();
		match.setTeamA("India");
		match.setTeamB("Australia");
		match.setStatus(MatchStatus.LIVE);
		match.setCurrentInnings(1);
		match.setTotalRuns(0);
		match.setTotalWickets(0);
		match.setLegalBallsBowled(legalBalls);
		return matchRepository.saveAndFlush(match);
	}

	private String signupAndLogin() throws Exception {
		String email = "fan-" + System.nanoTime() + "@example.com";
		mockMvc.perform(post("/api/auth/signup")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"email":"%s","password":"securePassword","name":"Cricket Fan"}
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
