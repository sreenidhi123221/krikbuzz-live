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
import com.krikbuzz.repository.MatchRepository;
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

	@Mock
	private PredictionService predictionService;

	@Mock
	private MatchRepository matchRepository;

	private BallService ballService;

	@BeforeEach
	void setUp() {
		ballService = new BallService(
			matchService,
			ballRepository,
			ballBroadcastService,
			predictionService,
			matchRepository
		);
	}

	@Test
	void savedBallIsBroadcastAfterSuccessfulPersistence() {
		Match match = new Match();
		setMatchId(match, 1L);
		Ball ball = new Ball();
		ball.setMatch(match);
		Ball savedBall = new Ball();
		savedBall.setMatch(match);
		when(matchRepository.findByIdForUpdate(1L)).thenReturn(java.util.Optional.of(match));
		when(ballRepository.saveAndFlush(ball)).thenReturn(savedBall);

		Ball result = ballService.saveBall(ball);

		assertSame(savedBall, result);
		verify(ballRepository).saveAndFlush(ball);
		verify(ballBroadcastService).broadcast(savedBall);
		verify(matchRepository).findByIdForUpdate(1L);
	}

	@Test
	void scoringFailureDoesNotRemovePersistedBroadcastDelivery() {
		Match match = new Match();
		setMatchId(match, 1L);
		Ball ball = new Ball();
		ball.setMatch(match);
		ball.setInnings(1);
		ball.setOverNumber(1);
		Ball savedBall = new Ball();
		savedBall.setMatch(match);
		savedBall.setInnings(1);
		savedBall.setOverNumber(1);
		when(matchRepository.findByIdForUpdate(1L)).thenReturn(java.util.Optional.of(match));
		when(ballRepository.saveAndFlush(ball)).thenReturn(savedBall);
		org.mockito.Mockito.doThrow(new RuntimeException("scoring failed"))
			.when(predictionService).scoreCompletedOver(match, 1, 1);

		Ball result = ballService.saveBall(ball);

		assertSame(savedBall, result);
		verify(ballBroadcastService).broadcast(savedBall);
		verify(predictionService).scoreCompletedOver(match, 1, 1);
	}

	@Test
	void failedPersistenceDoesNotBroadcast() {
		Match match = new Match();
		setMatchId(match, 1L);
		Ball ball = new Ball();
		ball.setMatch(match);
		when(matchRepository.findByIdForUpdate(1L)).thenReturn(java.util.Optional.of(match));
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

	private void setMatchId(Match match, Long id) {
		try {
			java.lang.reflect.Field field = Match.class.getDeclaredField("id");
			field.setAccessible(true);
			field.set(match, id);
		} catch (ReflectiveOperationException exception) {
			throw new RuntimeException(exception);
		}
	}
}
