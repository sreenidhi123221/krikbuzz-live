package com.krikbuzz.service;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.ExtraType;
import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.MatchStatus;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.MatchRepository;

@Service
@ConditionalOnProperty(name = "krikbuzz.demo.enabled", havingValue = "true")
public class MatchSimulatorService {

	private static final Logger log = LoggerFactory.getLogger(MatchSimulatorService.class);
	private static final String DEMO_TEAM_A = "India";
	private static final String DEMO_TEAM_B = "Australia";
	private static final int INNINGS_LEGAL_BALL_LIMIT = 120;
	private static final int INNINGS_WICKET_LIMIT = 10;

	private final MatchRepository matchRepository;
	private final BallRepository ballRepository;
	private final BallService ballService;
	private final ReentrantLock simulatorLock = new ReentrantLock();
	private final AtomicReference<Match> demoMatch = new AtomicReference<>();
	private int nextSequenceNumber = 1;
	private Supplier<DeliveryOutcome> outcomeSupplier = this::generateRandomOutcome;

	public MatchSimulatorService(
		MatchRepository matchRepository,
		BallRepository ballRepository,
		BallService ballService
	) {
		this.matchRepository = matchRepository;
		this.ballRepository = ballRepository;
		this.ballService = ballService;
	}

	public void setOutcomeSupplier(Supplier<DeliveryOutcome> outcomeSupplier) {
		this.outcomeSupplier = outcomeSupplier;
	}

	@Scheduled(fixedDelay = 3000)
	public void generateScheduledDelivery() {
		if (!simulatorLock.tryLock()) {
			return;
		}

		try {
			Match match = initializeDemoMatch();
			generateDelivery(match);
		} catch (Exception exception) {
			log.error("Demo match delivery failed; future deliveries will continue", exception);
		} finally {
			simulatorLock.unlock();
		}
	}

	public Match initializeDemoMatch() {
		Match existing = demoMatch.get();
		if (existing != null) {
			return existing;
		}

		synchronized (this) {
			existing = demoMatch.get();
			if (existing != null) {
				return existing;
			}

			List<Match> matches = matchRepository.findAll();
			for (Match match : matches) {
				if (DEMO_TEAM_A.equals(match.getTeamA()) && DEMO_TEAM_B.equals(match.getTeamB())) {
					resetMatchForFreshCycle(match);
					matchRepository.save(match);
					demoMatch.set(match);
					initializeSequenceNumber(match);
					return match;
				}
			}

			Match match = new Match();
			match.setTeamA(DEMO_TEAM_A);
			match.setTeamB(DEMO_TEAM_B);
			match.setStatus(MatchStatus.LIVE);
			match.setCurrentInnings(1);
			match.setTotalRuns(0);
			match.setTotalWickets(0);
			match.setLegalBallsBowled(0);

			Match saved = matchRepository.saveAndFlush(match);
			demoMatch.set(saved);
			nextSequenceNumber = 1;
			return saved;
		}
	}

	@Transactional
	public void generateDelivery(Match match) {
		Match lockedMatch = matchRepository.findByIdForUpdate(match.getId())
			.orElseThrow(() -> new jakarta.persistence.EntityNotFoundException(
				"Match not found with id: " + match.getId()
			));

		DeliveryOutcome outcome = outcomeSupplier.get();
		int beforeLegalBalls = lockedMatch.getLegalBallsBowled();
		int overNumber = (beforeLegalBalls / 6) + 1;
		int ballNumber = beforeLegalBalls % 6 + 1;

		Ball ball = new Ball();
		ball.setMatch(lockedMatch);
		ball.setSequenceNumber(nextSequenceNumber);
		ball.setInnings(lockedMatch.getCurrentInnings());
		ball.setOverNumber(overNumber);
		ball.setBallNumber(ballNumber);
		ball.setBatsmanRuns(outcome.batsmanRuns());
		ball.setExtraRuns(outcome.extraRuns());
		ball.setTotalRuns(outcome.batsmanRuns() + outcome.extraRuns());
		ball.setWicket(outcome.wicket());
		ball.setExtraType(outcome.extraType());

		try {
			Ball savedBall = ballService.saveBall(ball);
			if (savedBall == null) {
				throw new IllegalStateException("BallService returned no saved ball");
			}

			int newRuns = lockedMatch.getTotalRuns() + savedBall.getTotalRuns();
			int newWickets = lockedMatch.getTotalWickets() + (savedBall.isWicket() ? 1 : 0);
			int newLegalBalls = lockedMatch.getLegalBallsBowled()
				+ (outcome.legalDelivery() ? 1 : 0);

			nextSequenceNumber++;
			updateMatchScore(lockedMatch, newRuns, newWickets, newLegalBalls);
			try {
				matchRepository.save(lockedMatch);
			} catch (Exception exception) {
				restoreMatchScore(lockedMatch,
					lockedMatch.getTotalRuns() - savedBall.getTotalRuns(),
					lockedMatch.getTotalWickets() - (savedBall.isWicket() ? 1 : 0),
					lockedMatch.getLegalBallsBowled() - (outcome.legalDelivery() ? 1 : 0)
				);
				throw exception;
			}

			advanceInningsIfComplete(lockedMatch);
		} catch (Exception exception) {
			log.error("Delivery {} could not be persisted", nextSequenceNumber, exception);
		}
	}

	private void updateMatchScore(Match match, int runs, int wickets, int legalBalls) {
		match.setTotalRuns(runs);
		match.setTotalWickets(wickets);
		match.setLegalBallsBowled(legalBalls);
	}

	private void restoreMatchScore(Match match, int runs, int wickets, int legalBalls) {
		updateMatchScore(match, runs, wickets, legalBalls);
	}

	private void advanceInningsIfComplete(Match match) {
		if (match.getLegalBallsBowled() < INNINGS_LEGAL_BALL_LIMIT
			&& match.getTotalWickets() < INNINGS_WICKET_LIMIT) {
			return;
		}

		int previousRuns = match.getTotalRuns();
		int previousWickets = match.getTotalWickets();
		int previousLegalBalls = match.getLegalBallsBowled();
		int previousInnings = match.getCurrentInnings();

		if (match.getCurrentInnings() == 1) {
			match.setCurrentInnings(2);
			match.setStatus(MatchStatus.LIVE);
			updateMatchScore(match, 0, 0, 0);
			try {
				matchRepository.save(match);
			} catch (Exception exception) {
				match.setCurrentInnings(previousInnings);
				updateMatchScore(match, previousRuns, previousWickets, previousLegalBalls);
				throw exception;
			}
		} else {
			resetMatchForFreshCycle(match);
			try {
				matchRepository.save(match);
			} catch (Exception exception) {
				match.setCurrentInnings(previousInnings);
				updateMatchScore(match, previousRuns, previousWickets, previousLegalBalls);
				throw exception;
			}
		}
	}

	private void resetMatchForFreshCycle(Match match) {
		match.setStatus(MatchStatus.LIVE);
		match.setCurrentInnings(1);
		updateMatchScore(match, 0, 0, 0);
	}

	private void initializeSequenceNumber(Match match) {
		List<Ball> balls = ballRepository.findByMatchOrderBySequenceNumberAsc(match);
		int maximum = 0;
		for (Ball ball : balls) {
			maximum = Math.max(maximum, ball.getSequenceNumber());
		}
		nextSequenceNumber = maximum + 1;
	}

	private DeliveryOutcome generateRandomOutcome() {
		int roll = ThreadLocalRandom.current().nextInt(100);
		if (roll < 5) {
			return new DeliveryOutcome(0, 1, false, ExtraType.WIDE, false);
		}
		if (roll < 9) {
			int batterRuns = ThreadLocalRandom.current().nextInt(4);
			return new DeliveryOutcome(batterRuns, 1, false, ExtraType.NO_BALL, false);
		}
		if (roll < 17) {
			return new DeliveryOutcome(0, 0, true, null, true);
		}
		int[] runs = {0, 1, 2, 3, 4, 6};
		int batterRuns = runs[ThreadLocalRandom.current().nextInt(runs.length)];
		return new DeliveryOutcome(batterRuns, 0, false, null, true);
	}

	public static record DeliveryOutcome(
		int batsmanRuns,
		int extraRuns,
		boolean wicket,
		ExtraType extraType,
		boolean legalDelivery
	) {
	}
}
