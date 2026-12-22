package com.krikbuzz.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.MatchStatus;

@SpringBootTest
@Transactional
class MatchRepositoryIntegrationTest {

	@Autowired
	private MatchRepository matchRepository;

	@Autowired
	private BallRepository ballRepository;

	@Test
	void matchCanBeSavedAndRetrieved() {
		Match saved = matchRepository.saveAndFlush(createMatch("India", "Australia"));

		Optional<Match> retrieved = matchRepository.findById(saved.getId());

		assertThat(retrieved).isPresent();
		assertThat(retrieved.orElseThrow().getTeamA()).isEqualTo("India");
		assertThat(retrieved.orElseThrow().getTeamB()).isEqualTo("Australia");
	}

	@Test
	void ballCanBeSavedAndRetrieved() {
		Match savedMatch = matchRepository.saveAndFlush(createMatch("England", "South Africa"));
		Ball savedBall = ballRepository.saveAndFlush(createBall(savedMatch, 1, 1, 1));

		Optional<Ball> retrieved = ballRepository.findById(savedBall.getId());

		assertThat(retrieved).isPresent();
		assertThat(retrieved.orElseThrow().getMatch().getId()).isEqualTo(savedMatch.getId());
		assertThat(retrieved.orElseThrow().getSequenceNumber()).isEqualTo(1);
	}

	@Test
	void matchCanHaveMultipleBallsRetrievedInAscendingSequenceOrder() {
		Match savedMatch = matchRepository.saveAndFlush(createMatch("Pakistan", "New Zealand"));
		ballRepository.saveAndFlush(createBall(savedMatch, 3, 0, 3));
		ballRepository.saveAndFlush(createBall(savedMatch, 1, 1, 1));
		ballRepository.saveAndFlush(createBall(savedMatch, 2, 4, 2));

		List<Ball> balls = ballRepository.findByMatchOrderBySequenceNumberAsc(savedMatch);

		assertThat(balls).extracting(Ball::getSequenceNumber).containsExactly(1, 2, 3);
	}

	@Test
	void sameSequenceNumberCanExistForDifferentMatches() {
		Match firstMatch = matchRepository.saveAndFlush(createMatch("Sri Lanka", "Bangladesh"));
		Match secondMatch = matchRepository.saveAndFlush(createMatch("West Indies", "Afghanistan"));
		ballRepository.saveAndFlush(createBall(firstMatch, 7, 2, 1));
		ballRepository.saveAndFlush(createBall(secondMatch, 7, 6, 1));

		Optional<Ball> firstBall = ballRepository.findByMatchAndSequenceNumber(firstMatch, 7);
		Optional<Ball> secondBall = ballRepository.findByMatchAndSequenceNumber(secondMatch, 7);

		assertThat(firstBall).isPresent();
		assertThat(secondBall).isPresent();
		assertThat(firstBall.orElseThrow().getMatch().getId()).isEqualTo(firstMatch.getId());
		assertThat(secondBall.orElseThrow().getMatch().getId()).isEqualTo(secondMatch.getId());
	}

	@Test
	void ballsGreaterThanSequenceNumberAreReturnedInAscendingOrder() {
		Match savedMatch = matchRepository.saveAndFlush(createMatch("Ireland", "Zimbabwe"));
		ballRepository.saveAndFlush(createBall(savedMatch, 5, 1, 5));
		ballRepository.saveAndFlush(createBall(savedMatch, 2, 4, 2));
		ballRepository.saveAndFlush(createBall(savedMatch, 4, 0, 4));
		ballRepository.saveAndFlush(createBall(savedMatch, 7, 6, 1));

		List<Ball> balls = ballRepository.findByMatchAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(
			savedMatch,
			3
		);

		assertThat(balls).extracting(Ball::getSequenceNumber).containsExactly(4, 5, 7);
	}

	private Match createMatch(String teamA, String teamB) {
		Match match = new Match();
		match.setTeamA(teamA);
		match.setTeamB(teamB);
		match.setStatus(MatchStatus.SCHEDULED);
		match.setCurrentInnings(1);
		match.setTotalRuns(0);
		match.setTotalWickets(0);
		match.setLegalBallsBowled(0);
		return match;
	}

	private Ball createBall(Match match, int sequenceNumber, int batsmanRuns, int ballNumber) {
		Ball ball = new Ball();
		ball.setMatch(match);
		ball.setSequenceNumber(sequenceNumber);
		ball.setInnings(1);
		ball.setOverNumber((sequenceNumber - 1) / 6);
		ball.setBallNumber(ballNumber);
		ball.setBatsmanRuns(batsmanRuns);
		ball.setExtraRuns(0);
		ball.setTotalRuns(batsmanRuns);
		ball.setWicket(false);
		return ball;
	}
}
