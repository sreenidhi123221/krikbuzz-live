package com.krikbuzz.controller;

import static org.mockito.Mockito.when;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.context.support.WithMockUser;

import com.krikbuzz.config.SecurityConfig;
import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.MatchStatus;
import com.krikbuzz.service.BallService;
import com.krikbuzz.service.MatchService;
import com.krikbuzz.security.JwtAuthenticationFilter;
import com.krikbuzz.repository.UserRepository;
import com.krikbuzz.service.JwtService;
import com.krikbuzz.service.MatchSimulatorService;

import jakarta.persistence.EntityNotFoundException;

@WebMvcTest(MatchController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class MatchControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private MatchService matchService;

	@MockitoBean
	private BallService ballService;

	@MockitoBean
	private JwtService jwtService;

	@MockitoBean
	private UserRepository userRepository;

	@MockitoBean
	private MatchSimulatorService matchSimulatorService;

	@Test
	void unauthenticatedSimulationRequestReturnsUnauthorized() throws Exception {
		mockMvc.perform(post("/api/matches/1/simulate"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	@WithMockUser(roles = "FAN")
	void fanCannotTriggerSimulation() throws Exception {
		mockMvc.perform(post("/api/matches/1/simulate"))
			.andExpect(status().isForbidden());
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void adminCanTriggerSimulation() throws Exception {
		Match match = createMatch(1L, "India", "Australia", MatchStatus.LIVE);
		when(matchService.getMatchById(1L)).thenReturn(match);

		mockMvc.perform(post("/api/matches/1/simulate"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.matchId").value(1))
			.andExpect(jsonPath("$.status").value("simulation-triggered"));
	}

	@Test
	@WithMockUser(roles = "FAN")
	void fanCanAccessPermittedMatchEndpoint() throws Exception {
		List<Ball> balls = List.of();
		when(ballService.getBallsAfterSequenceNumber(1L, 0)).thenReturn(balls);

		mockMvc.perform(get("/api/matches/1/balls").param("since", "0"))
			.andExpect(status().isOk());
	}

	@Test
	void approvedOriginReceivesCorsHeaderForGetRequest() throws Exception {
		when(matchService.getAllMatches()).thenReturn(List.of());

		mockMvc.perform(get("/api/matches")
				.header("Origin", "http://localhost:5173"))
			.andExpect(status().isOk())
			.andExpect(header().string(
				"Access-Control-Allow-Origin",
				"http://localhost:5173"
			));
	}

	@Test
	void optionsPreflightIsHandledForApprovedOrigin() throws Exception {
		mockMvc.perform(options("/api/matches")
				.header("Origin", "http://localhost:5173")
				.header("Access-Control-Request-Method", "GET")
				.header("Access-Control-Request-Headers", "Authorization,Content-Type"))
			.andExpect(status().isOk())
			.andExpect(header().string(
				"Access-Control-Allow-Origin",
				"http://localhost:5173"
			))
			.andExpect(header().string(
				"Access-Control-Allow-Methods",
				containsString("GET")
			))
			.andExpect(header().string(
				"Access-Control-Allow-Headers",
				containsString("Authorization")
			))
			.andExpect(header().string("Access-Control-Allow-Credentials", "true"));
	}

	@Test
	void unapprovedOriginDoesNotReceiveCorsAccess() throws Exception {
		when(matchService.getAllMatches()).thenReturn(List.of());

		mockMvc.perform(get("/api/matches")
				.header("Origin", "http://localhost:3000"))
			.andExpect(status().isForbidden())
			.andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
	}

	@Test
	void getAllMatchesReturnsOkAndJsonFields() throws Exception {
		Match match = createMatch(1L, "India", "Australia", MatchStatus.LIVE);
		when(matchService.getAllMatches()).thenReturn(List.of(match));

		mockMvc.perform(get("/api/matches"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0].id").value(1))
			.andExpect(jsonPath("$[0].teamA").value("India"))
			.andExpect(jsonPath("$[0].teamB").value("Australia"))
			.andExpect(jsonPath("$[0].status").value("LIVE"))
			.andExpect(jsonPath("$[0].currentInnings").value(1))
			.andExpect(jsonPath("$[0].totalRuns").value(42))
			.andExpect(jsonPath("$[0].totalWickets").value(3))
			.andExpect(jsonPath("$[0].legalBallsBowled").value(24));
	}

	@Test
	void getMatchesFilteredByLiveReturnsOnlyLiveMatches() throws Exception {
		Match liveMatch = createMatch(2L, "England", "South Africa", MatchStatus.LIVE);
		when(matchService.getMatchesByStatus(MatchStatus.LIVE)).thenReturn(List.of(liveMatch));

		mockMvc.perform(get("/api/matches").param("status", "LIVE"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.length()").value(1))
			.andExpect(jsonPath("$[0].id").value(2))
			.andExpect(jsonPath("$[0].status").value("LIVE"));
	}

	@Test
	void getMatchByIdReturnsOkAndJsonFields() throws Exception {
		Match match = createMatch(3L, "Pakistan", "New Zealand", MatchStatus.COMPLETED);
		when(matchService.getMatchById(3L)).thenReturn(match);

		mockMvc.perform(get("/api/matches/3"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(3))
			.andExpect(jsonPath("$.teamA").value("Pakistan"))
			.andExpect(jsonPath("$.teamB").value("New Zealand"))
			.andExpect(jsonPath("$.status").value("COMPLETED"))
			.andExpect(jsonPath("$.totalRuns").value(42))
			.andExpect(jsonPath("$.createdAt").exists());
	}

	@Test
	void getNonexistentMatchReturnsNotFound() throws Exception {
		when(matchService.getMatchById(99L))
			.thenThrow(new EntityNotFoundException("Match not found with id: 99"));

		mockMvc.perform(get("/api/matches/99"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error").value("Match not found"));
	}

	@Test
	void getAllBallsWhenSinceIsZeroReturnsJsonArray() throws Exception {
		List<Ball> balls = List.of(createBall(1, 1, 1, 1), createBall(2, 1, 1, 2));
		when(ballService.getBallsAfterSequenceNumber(1L, 0)).thenReturn(balls);

		mockMvc.perform(get("/api/matches/1/balls").param("since", "0"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.balls").isArray())
			.andExpect(jsonPath("$.balls.length()").value(2))
			.andExpect(jsonPath("$.balls[0].sequenceNumber").value(1))
			.andExpect(jsonPath("$.balls[1].sequenceNumber").value(2));
	}

	@Test
	void getBallsAfterSequenceReturnsFilteredJsonArrayInOrder() throws Exception {
		List<Ball> balls = List.of(createBall(3, 1, 1, 3), createBall(4, 1, 1, 4));
		when(ballService.getBallsAfterSequenceNumber(1L, 2)).thenReturn(balls);

		mockMvc.perform(get("/api/matches/1/balls").param("since", "2"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.balls.length()").value(2))
			.andExpect(jsonPath("$.balls[0].sequenceNumber").value(3))
			.andExpect(jsonPath("$.balls[1].sequenceNumber").value(4))
			.andExpect(jsonPath("$.balls[0].overNumber").value(1))
			.andExpect(jsonPath("$.balls[0].ballNumber").value(3))
			.andExpect(jsonPath("$.balls[0].totalRuns").value(6));
	}

	@Test
	void getBallsDefaultsSinceToZero() throws Exception {
		List<Ball> balls = List.of(createBall(1, 1, 1, 1));
		when(ballService.getBallsAfterSequenceNumber(1L, 0)).thenReturn(balls);

		mockMvc.perform(get("/api/matches/1/balls"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.balls.length()").value(1));
	}

	@Test
	void getBallsReturnsEmptyArrayWhenNoNewerBallsExist() throws Exception {
		when(ballService.getBallsAfterSequenceNumber(1L, 10)).thenReturn(List.of());

		mockMvc.perform(get("/api/matches/1/balls").param("since", "10"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.balls").isArray())
			.andExpect(jsonPath("$.balls.length()").value(0));
	}

	@Test
	void getBallsForUnknownMatchReturnsNotFound() throws Exception {
		when(ballService.getBallsAfterSequenceNumber(99L, 0))
			.thenThrow(new EntityNotFoundException("Match not found with id: 99"));

		mockMvc.perform(get("/api/matches/99/balls").param("since", "0"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error").value("Match not found"));
	}

	private Match createMatch(Long id, String teamA, String teamB, MatchStatus status) {
		Match match = org.mockito.Mockito.mock(Match.class);
		when(match.getId()).thenReturn(id);
		when(match.getTeamA()).thenReturn(teamA);
		when(match.getTeamB()).thenReturn(teamB);
		when(match.getStatus()).thenReturn(status);
		when(match.getCurrentInnings()).thenReturn(1);
		when(match.getTotalRuns()).thenReturn(42);
		when(match.getTotalWickets()).thenReturn(3);
		when(match.getLegalBallsBowled()).thenReturn(24);
		when(match.getCreatedAt()).thenReturn(LocalDateTime.of(2026, 1, 1, 12, 0));
		return match;
	}

	private Ball createBall(int id, int innings, int overNumber, int sequenceNumber) {
		Ball ball = org.mockito.Mockito.mock(Ball.class);
		when(ball.getId()).thenReturn((long) id);
		when(ball.getSequenceNumber()).thenReturn(sequenceNumber);
		when(ball.getInnings()).thenReturn(innings);
		when(ball.getOverNumber()).thenReturn(overNumber);
		when(ball.getBallNumber()).thenReturn(sequenceNumber);
		when(ball.getBatsmanRuns()).thenReturn(4);
		when(ball.getExtraRuns()).thenReturn(2);
		when(ball.getTotalRuns()).thenReturn(6);
		when(ball.isWicket()).thenReturn(false);
		when(ball.getCreatedAt()).thenReturn(LocalDateTime.of(2026, 1, 1, 12, 0));
		return ball;
	}
}
