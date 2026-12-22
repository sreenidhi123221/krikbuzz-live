package com.krikbuzz.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.MatchStatus;
import com.krikbuzz.repository.MatchRepository;

import jakarta.persistence.EntityNotFoundException;

@ExtendWith(MockitoExtension.class)
class MatchServiceTest {

	@Mock
	private MatchRepository matchRepository;

	private MatchService matchService;

	@BeforeEach
	void setUp() {
		matchService = new MatchService(matchRepository);
	}

	@Test
	void retrievesAllMatches() {
		List<Match> matches = List.of(new Match(), new Match());
		when(matchRepository.findAll()).thenReturn(matches);

		List<Match> result = matchService.getAllMatches();

		assertEquals(matches, result);
		verify(matchRepository).findAll();
	}

	@Test
	void retrievesMatchesByStatus() {
		List<Match> matches = List.of(new Match());
		when(matchRepository.findByStatus(MatchStatus.LIVE)).thenReturn(matches);

		List<Match> result = matchService.getMatchesByStatus(MatchStatus.LIVE);

		assertEquals(matches, result);
		verify(matchRepository).findByStatus(MatchStatus.LIVE);
	}

	@Test
	void retrievesMatchById() {
		Match match = new Match();
		when(matchRepository.findById(1L)).thenReturn(Optional.of(match));

		Match result = matchService.getMatchById(1L);

		assertSame(match, result);
		verify(matchRepository).findById(1L);
	}

	@Test
	void throwsWhenMatchIdDoesNotExist() {
		when(matchRepository.findById(99L)).thenReturn(Optional.empty());

		EntityNotFoundException exception = assertThrows(
			EntityNotFoundException.class,
			() -> matchService.getMatchById(99L)
		);

		assertEquals("Match not found with id: 99", exception.getMessage());
		verify(matchRepository).findById(99L);
	}
}
