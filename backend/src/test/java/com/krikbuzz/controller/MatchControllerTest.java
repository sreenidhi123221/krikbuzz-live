package com.krikbuzz.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

import com.krikbuzz.config.SecurityConfig;
import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.MatchStatus;
import com.krikbuzz.service.MatchService;

import jakarta.persistence.EntityNotFoundException;

@WebMvcTest(MatchController.class)
@Import(SecurityConfig.class)
class MatchControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private MatchService matchService;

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
}
