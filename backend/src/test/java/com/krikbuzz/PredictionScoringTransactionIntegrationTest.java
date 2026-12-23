package com.krikbuzz;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.ExtraType;
import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.MatchStatus;
import com.krikbuzz.entity.Prediction;
import com.krikbuzz.entity.PredictionBucket;
import com.krikbuzz.entity.PredictionStatus;
import com.krikbuzz.entity.Role;
import com.krikbuzz.entity.User;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.repository.PredictionRepository;
import com.krikbuzz.repository.UserRepository;
import com.krikbuzz.service.BallService;

@SpringBootTest
class PredictionScoringTransactionIntegrationTest {

	@Autowired private MatchRepository matchRepository;
	@Autowired private BallRepository ballRepository;
	@Autowired private PredictionRepository predictionRepository;
	@Autowired private UserRepository userRepository;
	@Autowired private BallService ballService;

	@BeforeEach
	void cleanUp() {
		predictionRepository.deleteAll();
		ballRepository.deleteAll();
		matchRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	void predictionStatusAndPointsAreCommittedAfterBallCallback() {
		User user = new User();
		user.setName("Fan");
		user.setEmail("transaction-fan@example.com");
		user.setPassword("$2a$10$test-only-not-used-for-authentication");
		user.setRole(Role.FAN);
		user = userRepository.saveAndFlush(user);

		Match match = new Match();
		match.setTeamA("India");
		match.setTeamB("Australia");
		match.setStatus(MatchStatus.LIVE);
		match.setCurrentInnings(1);
		match.setTotalRuns(0);
		match.setTotalWickets(0);
		match.setLegalBallsBowled(0);
		match = matchRepository.saveAndFlush(match);

		Prediction prediction = new Prediction();
		prediction.setUser(user);
		prediction.setMatch(match);
		prediction.setInnings(1);
		prediction.setOverNumber(1);
		prediction.setBucket(PredictionBucket.SIX_TO_TEN);
		prediction.setPoints(0);
		prediction.setStatus(PredictionStatus.PENDING);
		predictionRepository.saveAndFlush(prediction);

		for (int sequence = 1; sequence <= 7; sequence++) {
			Ball ball = new Ball();
			ball.setMatch(match);
			ball.setSequenceNumber(sequence);
			ball.setInnings(1);
			ball.setOverNumber(1);
			ball.setBallNumber(sequence);
			ball.setBatsmanRuns(2);
			ball.setExtraRuns(0);
			ball.setTotalRuns(2);
			ball.setWicket(false);
			if (sequence == 1) {
				ball.setExtraType(ExtraType.WIDE);
				ball.setExtraRuns(1);
				ball.setBatsmanRuns(0);
				ball.setTotalRuns(1);
			}
			ballService.saveBall(ball);
		}

		Prediction committed = predictionRepository.findAll().get(0);
		assertThat(committed.getStatus()).isEqualTo(PredictionStatus.SCORED);
		assertThat(committed.getPoints()).isEqualTo(3);
		assertThat(committed.getScoredAt()).isNotNull();
		assertThat(ballRepository.count()).isEqualTo(7);
	}
}
