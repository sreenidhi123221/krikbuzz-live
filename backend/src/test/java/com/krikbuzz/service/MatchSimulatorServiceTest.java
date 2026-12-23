package com.krikbuzz.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.AnnotatedElementUtils;

import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.ExtraType;
import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.MatchStatus;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.MatchRepository;

@ExtendWith(MockitoExtension.class)
class MatchSimulatorServiceTest {

	@Mock
	private MatchRepository matchRepository;

	@Mock
	private BallRepository ballRepository;

	@Mock
	private BallService ballService;

	private MatchSimulatorService simulator;

	@BeforeEach
	void setUp() {
		simulator = new MatchSimulatorService(matchRepository, ballRepository, ballService);
	}

	@Test
	void demoMatchIsCreatedOnlyOnce() {
		when(matchRepository.findAll()).thenReturn(List.of());
		when(matchRepository.saveAndFlush(any(Match.class))).thenAnswer(invocation -> {
			Match match = invocation.getArgument(0);
			setId(match, 1L);
			return match;
		});

		Match first = simulator.initializeDemoMatch();
		Match second = simulator.initializeDemoMatch();

		assertEquals(first, second);
		assertEquals("India", first.getTeamA());
		assertEquals("Australia", first.getTeamB());
		assertEquals(MatchStatus.LIVE, first.getStatus());
		assertEquals(1, first.getCurrentInnings());
		verify(matchRepository).saveAndFlush(any(Match.class));
		verify(matchRepository).findAll();
	}

	@Test
	void deliveryIsPersistedAndSequenceIncreases() {
		Match match = createMatch(1L);
		when(matchRepository.findByIdForUpdate(1L)).thenReturn(java.util.Optional.of(match));
		simulator.setOutcomeSupplier(() ->
			new MatchSimulatorService.DeliveryOutcome(4, 0, false, null, true)
		);
		when(ballService.saveBall(any(Ball.class))).thenAnswer(invocation -> invocation.getArgument(0));

		simulator.generateDelivery(match);
		simulator.generateDelivery(match);

		org.mockito.ArgumentCaptor<Ball> captor = org.mockito.ArgumentCaptor.forClass(Ball.class);
		verify(ballService, org.mockito.Mockito.times(2)).saveBall(captor.capture());
		assertEquals(1, captor.getAllValues().get(0).getSequenceNumber());
		assertEquals(2, captor.getAllValues().get(1).getSequenceNumber());
		assertEquals(8, match.getTotalRuns());
		assertEquals(2, match.getLegalBallsBowled());
	}

	@Test
	void legalDeliveryUpdatesWicketsAndRuns() {
		Match match = createMatch(1L);
		when(matchRepository.findByIdForUpdate(1L)).thenReturn(java.util.Optional.of(match));
		simulator.setOutcomeSupplier(() ->
			new MatchSimulatorService.DeliveryOutcome(6, 0, true, null, true)
		);
		when(ballService.saveBall(any(Ball.class))).thenAnswer(invocation -> invocation.getArgument(0));

		simulator.generateDelivery(match);

		assertEquals(6, match.getTotalRuns());
		assertEquals(1, match.getTotalWickets());
		assertEquals(1, match.getLegalBallsBowled());
	}

	@Test
	void wideDoesNotIncrementLegalBallCount() {
		Match match = createMatch(1L);
		when(matchRepository.findByIdForUpdate(1L)).thenReturn(java.util.Optional.of(match));
		simulator.setOutcomeSupplier(() ->
			new MatchSimulatorService.DeliveryOutcome(0, 1, false, ExtraType.WIDE, false)
		);
		when(ballService.saveBall(any(Ball.class))).thenAnswer(invocation -> invocation.getArgument(0));

		simulator.generateDelivery(match);

		assertEquals(1, match.getTotalRuns());
		assertEquals(0, match.getLegalBallsBowled());
	}

	@Test
	void noBallDoesNotIncrementLegalBallCount() {
		Match match = createMatch(1L);
		when(matchRepository.findByIdForUpdate(1L)).thenReturn(java.util.Optional.of(match));
		simulator.setOutcomeSupplier(() ->
			new MatchSimulatorService.DeliveryOutcome(2, 1, false, ExtraType.NO_BALL, false)
		);
		when(ballService.saveBall(any(Ball.class))).thenAnswer(invocation -> invocation.getArgument(0));

		simulator.generateDelivery(match);

		assertEquals(3, match.getTotalRuns());
		assertEquals(0, match.getLegalBallsBowled());
	}

	@Test
	void failedPersistenceDoesNotUpdateScoreboard() {
		Match match = createMatch(1L);
		when(matchRepository.findByIdForUpdate(1L)).thenReturn(java.util.Optional.of(match));
		simulator.setOutcomeSupplier(() ->
			new MatchSimulatorService.DeliveryOutcome(6, 0, true, null, true)
		);
		when(ballService.saveBall(any(Ball.class)))
			.thenThrow(new RuntimeException("database failure"));

		simulator.generateDelivery(match);

		assertEquals(0, match.getTotalRuns());
		assertEquals(0, match.getTotalWickets());
		assertEquals(0, match.getLegalBallsBowled());
		verify(matchRepository, never()).save(any(Match.class));
	}

	@Test
	void simulatorActivationCanBeConfiguredWithAProperty() {
		ConditionalOnProperty property =
			AnnotatedElementUtils.findMergedAnnotation(MatchSimulatorService.class, ConditionalOnProperty.class);

		assertNotNull(property);
		assertEquals("krikbuzz.demo.enabled", property.name()[0]);
		assertEquals("true", property.havingValue());
		assertTrue(property.name().length > 0);
	}

	private Match createMatch(Long id) {
		Match match = new Match();
		setId(match, id);
		match.setTeamA("India");
		match.setTeamB("Australia");
		match.setStatus(MatchStatus.LIVE);
		match.setCurrentInnings(1);
		match.setTotalRuns(0);
		match.setTotalWickets(0);
		match.setLegalBallsBowled(0);
		return match;
	}

	private void setId(Match match, Long id) {
		try {
			Field field = Match.class.getDeclaredField("id");
			field.setAccessible(true);
			field.set(match, id);
		} catch (ReflectiveOperationException exception) {
			throw new RuntimeException(exception);
		}
	}
}
