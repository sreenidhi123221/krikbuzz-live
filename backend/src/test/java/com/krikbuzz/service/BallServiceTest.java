package com.krikbuzz.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.never;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.Match;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.websocket.BallBroadcastService;

import jakarta.persistence.EntityNotFoundException;

@ExtendWith(MockitoExtension.class)
class BallServiceTest {

	@Mock
	private MatchService matchService;

	@Mock
	private BallRepository ballRepository;

	@Mock
	private BallBroadcastService ballBroadcastService;

	private BallService ballService;

	@BeforeEach
	void setUp() {
		ballService = new BallService(matchService, ballRepository, ballBroadcastService);
	}

	@Test
	void savedBallIsBroadcastAfterSuccessfulPersistence() {
		Ball ball = new Ball();
		Ball savedBall = new Ball();
		when(ballRepository.saveAndFlush(ball)).thenReturn(savedBall);

		Ball result = ballService.saveBall(ball);

		assertSame(savedBall, result);
		verify(ballRepository).saveAndFlush(ball);
		verify(ballBroadcastService).broadcast(savedBall);
	}

	@Test
	void failedPersistenceDoesNotBroadcast() {
		Ball ball = new Ball();
		when(ballRepository.saveAndFlush(ball)).thenThrow(new RuntimeException("database failure"));

		assertThrows(RuntimeException.class, () -> ballService.saveBall(ball));

		verify(ballBroadcastService, never()).broadcast(org.mockito.ArgumentMatchers.any(Ball.class));
	}

	@Test
	void retrievesAllBallsAfterSequenceZero() {
		Match match = new Match();
		List<Ball> balls = List.of(new Ball(), new Ball());
		when(matchService.getMatchById(1L)).thenReturn(match);
		when(ballRepository.findByMatchAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(match, 0))
			.thenReturn(balls);

		List<Ball> result = ballService.getBallsAfterSequenceNumber(1L, 0);

		assertEquals(balls, result);
		verify(ballRepository).findByMatchAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(match, 0);
	}

	@Test
	void retrievesOnlyBallsAfterSuppliedSequence() {
		Match match = new Match();
		List<Ball> balls = List.of(new Ball(), new Ball());
		when(matchService.getMatchById(1L)).thenReturn(match);
		when(ballRepository.findByMatchAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(match, 2))
			.thenReturn(balls);

		List<Ball> result = ballService.getBallsAfterSequenceNumber(1L, 2);

		assertEquals(balls, result);
		verify(ballRepository).findByMatchAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(match, 2);
	}

	@Test
	void returnsEmptyListWhenNoNewerBallsExist() {
		Match match = new Match();
		when(matchService.getMatchById(1L)).thenReturn(match);
		when(ballRepository.findByMatchAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(match, 10))
			.thenReturn(List.of());

		List<Ball> result = ballService.getBallsAfterSequenceNumber(1L, 10);

		assertEquals(List.of(), result);
	}

	@Test
	void rejectsUnknownMatch() {
		when(matchService.getMatchById(99L))
			.thenThrow(new EntityNotFoundException("Match not found with id: 99"));

		assertThrows(
			EntityNotFoundException.class,
			() -> ballService.getBallsAfterSequenceNumber(99L, 0)
		);
	}
}
