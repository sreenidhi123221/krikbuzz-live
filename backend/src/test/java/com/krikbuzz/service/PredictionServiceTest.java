package com.krikbuzz.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.ExtraType;
import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.MatchStatus;
import com.krikbuzz.entity.Prediction;
import com.krikbuzz.entity.PredictionBucket;
import com.krikbuzz.entity.PredictionStatus;
import com.krikbuzz.entity.User;
import com.krikbuzz.dto.LeaderboardEntryResponse;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.repository.PredictionRepository;
import com.krikbuzz.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class PredictionServiceTest {

	@Mock private MatchRepository matchRepository;
	@Mock private PredictionRepository predictionRepository;
	@Mock private BallRepository ballRepository;
	@Mock private UserRepository userRepository;

	private PredictionService predictionService;

	@BeforeEach
	void setUp() {
		predictionService = new PredictionService(
			matchRepository,
			predictionRepository,
			ballRepository,
			userRepository
		);
	}

	@AfterEach
	void clearSecurityContext() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void leaderboardAggregatesScoresAndUsesCompetitionRanking() {
		Match match = new Match();
		User alice = new User();
		alice.setName("Alice");
		User bob = new User();
		bob.setName("Bob");
		User pending = new User();
		pending.setName("Pending Fan");

		Prediction aliceOne = leaderboardPrediction(alice, match, PredictionStatus.SCORED, 10);
		Prediction aliceTwo = leaderboardPrediction(alice, match, PredictionStatus.SCORED, 10);
		Prediction bobOne = leaderboardPrediction(bob, match, PredictionStatus.SCORED, 20);
		Prediction pendingOne = leaderboardPrediction(pending, match, PredictionStatus.PENDING, 0);

		when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
		when(predictionRepository.findByMatch(match)).thenReturn(
			List.of(aliceOne, bobOne, aliceTwo, pendingOne)
		);

		List<LeaderboardEntryResponse> leaderboard = predictionService.getLeaderboard(1L);

		assertThat(leaderboard).hasSize(3);
		assertThat(leaderboard.get(0).displayName()).isEqualTo("Alice");
		assertThat(leaderboard.get(0).rank()).isEqualTo(1);
		assertThat(leaderboard.get(0).totalPoints()).isEqualTo(20);
		assertThat(leaderboard.get(0).scoredPredictions()).isEqualTo(2);
		assertThat(leaderboard.get(1).displayName()).isEqualTo("Bob");
		assertThat(leaderboard.get(1).rank()).isEqualTo(1);
		assertThat(leaderboard.get(1).totalPoints()).isEqualTo(20);
		assertThat(leaderboard.get(1).scoredPredictions()).isEqualTo(1);
		assertThat(leaderboard.get(2).displayName()).isEqualTo("Pending Fan");
		assertThat(leaderboard.get(2).rank()).isEqualTo(3);
		assertThat(leaderboard.get(2).totalPoints()).isEqualTo(0);
		assertThat(leaderboard.get(2).scoredPredictions()).isEqualTo(0);
	}

	@Test
	void leaderboardHandlesEqualScoresAndEmptyPredictions() {
		Match match = new Match();
		User alice = new User();
		alice.setName("Alice");
		User bob = new User();
		bob.setName("Bob");
		Prediction aliceOne = leaderboardPrediction(alice, match, PredictionStatus.SCORED, 10);
		Prediction bobOne = leaderboardPrediction(bob, match, PredictionStatus.SCORED, 10);

		when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
		when(predictionRepository.findByMatch(match)).thenReturn(List.of(aliceOne, bobOne));
		List<LeaderboardEntryResponse> tied = predictionService.getLeaderboard(1L);
		assertThat(tied).extracting(LeaderboardEntryResponse::rank).containsExactly(1, 1);
		assertThat(tied).extracting(LeaderboardEntryResponse::displayName).containsExactly("Alice", "Bob");

		when(predictionRepository.findByMatch(match)).thenReturn(List.of());
		assertThat(predictionService.getLeaderboard(1L)).isEmpty();
	}

	@Test
	void leaderboardRejectsUnknownMatch() {
		when(matchRepository.findById(99L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> predictionService.getLeaderboard(99L))
			.isInstanceOf(jakarta.persistence.EntityNotFoundException.class)
			.hasMessage("Match not found");
	}

	@Test
	void bucketAndAdjacencyScoringRules() {
		assertThat(PredictionService.bucketForRuns(5)).isEqualTo(PredictionBucket.ZERO_TO_FIVE);
		assertThat(PredictionService.bucketForRuns(6)).isEqualTo(PredictionBucket.SIX_TO_TEN);
		assertThat(PredictionService.bucketForRuns(10)).isEqualTo(PredictionBucket.SIX_TO_TEN);
		assertThat(PredictionService.bucketForRuns(11)).isEqualTo(PredictionBucket.ELEVEN_PLUS);

		assertThat(PredictionService.pointsFor(PredictionBucket.SIX_TO_TEN, PredictionBucket.SIX_TO_TEN))
			.isEqualTo(10);
		assertThat(PredictionService.pointsFor(PredictionBucket.ZERO_TO_FIVE, PredictionBucket.SIX_TO_TEN))
			.isEqualTo(3);
		assertThat(PredictionService.pointsFor(PredictionBucket.ELEVEN_PLUS, PredictionBucket.ZERO_TO_FIVE))
			.isEqualTo(0);
	}

	@Test
	void predictionIsRejectedAfterOverStarts() {
		User user = new User();
		user.setEmail("fan@example.com");
		Match match = new Match();
		match.setStatus(MatchStatus.LIVE);
		match.setCurrentInnings(1);
		match.setLegalBallsBowled(6);
		SecurityContextHolder.getContext().setAuthentication(
			new UsernamePasswordAuthenticationToken("fan@example.com", null, List.of())
		);
		when(userRepository.findByEmail("fan@example.com")).thenReturn(Optional.of(user));
		when(matchRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(match));

		assertThatThrownBy(() -> predictionService.submit(
			1L,
			new com.krikbuzz.dto.PredictionRequest(
				1,
				1,
				PredictionBucket.SIX_TO_TEN
			)
		)).isInstanceOf(PredictionService.PredictionLockedException.class);
	}

	@Test
	void predictionIsRejectedAfterFirstLegalBallWideOrNoBall() {
		for (ExtraType extraType : List.of(ExtraType.WIDE, ExtraType.NO_BALL)) {
			User user = new User();
			user.setEmail(extraType.name().toLowerCase() + "@example.com");
			Match match = new Match();
			match.setStatus(MatchStatus.LIVE);
			match.setCurrentInnings(1);
			match.setLegalBallsBowled(0);
			SecurityContextHolder.getContext().setAuthentication(
				new UsernamePasswordAuthenticationToken(user.getEmail(), null, List.of())
			);
			when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
			when(matchRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(match));
			when(ballRepository.existsByMatchAndInningsAndOverNumber(match, 1, 1)).thenReturn(true);

			assertThatThrownBy(() -> predictionService.submit(
				1L,
				new com.krikbuzz.dto.PredictionRequest(
					1,
					1,
					PredictionBucket.SIX_TO_TEN
				)
			)).isInstanceOf(PredictionService.PredictionLockedException.class);
		}
	}

	@Test
	void futureOverIsAcceptedWhilePastOverIsLocked() {
		User user = new User();
		user.setEmail("fan@example.com");
		Match match = new Match();
		match.setStatus(MatchStatus.LIVE);
		match.setCurrentInnings(1);
		match.setLegalBallsBowled(6);
		SecurityContextHolder.getContext().setAuthentication(
			new UsernamePasswordAuthenticationToken("fan@example.com", null, List.of())
		);
		when(userRepository.findByEmail("fan@example.com")).thenReturn(Optional.of(user));
		when(matchRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(match));
		when(predictionRepository.findByUserAndMatchAndInningsAndOverNumber(
			user, match, 1, 2
		)).thenReturn(Optional.empty());
		when(ballRepository.existsByMatchAndInningsAndOverNumber(match, 1, 2)).thenReturn(false);
		when(predictionRepository.saveAndFlush(org.mockito.ArgumentMatchers.any(Prediction.class)))
			.thenAnswer(invocation -> invocation.getArgument(0));

		assertThatThrownBy(() -> predictionService.submit(
			1L,
			new com.krikbuzz.dto.PredictionRequest(1, 1, PredictionBucket.SIX_TO_TEN)
		)).isInstanceOf(PredictionService.PredictionLockedException.class);

		assertThat(predictionService.submit(
			1L,
			new com.krikbuzz.dto.PredictionRequest(1, 2, PredictionBucket.SIX_TO_TEN)
		).over()).isEqualTo(2);
	}

	@Test
	void wideAndNoBallDoNotCountAsLegalBallsAndByesDo() {
		Match match = new Match();
		match.setStatus(MatchStatus.LIVE);
		match.setCurrentInnings(1);

		Prediction prediction = new Prediction();
		prediction.setBucket(PredictionBucket.SIX_TO_TEN);
		when(predictionRepository.findByMatchAndInningsAndOverNumberAndStatus(
			match, 1, 1, PredictionStatus.PENDING
		)).thenReturn(List.of(prediction));

		Ball wide = ball(ExtraType.WIDE, 1);
		Ball noBall = ball(ExtraType.NO_BALL, 3);
		Ball byes = ball(ExtraType.BYE, 4);
		Ball legByes = ball(ExtraType.LEG_BYE, 2);
		Ball normalOne = ball(null, 1);
		Ball normalTwo = ball(null, 1);
		Ball normalThree = ball(null, 1);
		Ball normalFour = ball(null, 1);
		when(ballRepository.findByMatchAndInningsAndOverNumberOrderBySequenceNumberAsc(
			match, 1, 1
		)).thenReturn(List.of(
			wide,
			noBall,
			byes,
			legByes,
			normalOne,
			normalTwo,
			normalThree,
			normalFour
		));

		predictionService.scoreCompletedOver(match, 1, 1);

		assertThat(prediction.getStatus()).isEqualTo(PredictionStatus.SCORED);
		assertThat(prediction.getPoints()).isEqualTo(3);
		assertThat(prediction.getScoredAt()).isNotNull();
	}

	@Test
	void eachPredictionIsScoredOnlyOnce() {
		Match match = new Match();
		Prediction prediction = new Prediction();
		prediction.setBucket(PredictionBucket.ELEVEN_PLUS);
		when(predictionRepository.findByMatchAndInningsAndOverNumberAndStatus(
			match, 1, 1, PredictionStatus.PENDING
		)).thenReturn(List.of(prediction));

		Ball ballOne = ball(null, 2);
		Ball ballTwo = ball(null, 2);
		Ball ballThree = ball(null, 2);
		Ball ballFour = ball(null, 2);
		Ball ballFive = ball(null, 2);
		Ball ballSix = ball(null, 2);
		when(ballRepository.findByMatchAndInningsAndOverNumberOrderBySequenceNumberAsc(
			match, 1, 1
		)).thenReturn(List.of(ballOne, ballTwo, ballThree, ballFour, ballFive, ballSix));

		predictionService.scoreCompletedOver(match, 1, 1);

		assertThat(prediction.getPoints()).isEqualTo(10);
		assertThat(prediction.getStatus()).isEqualTo(PredictionStatus.SCORED);
		org.mockito.Mockito.verify(predictionRepository).saveAll(List.of(prediction));
	}

	@Test
	void wideAfterSixthLegalDeliveryDoesNotRescoreCompletedOver() {
		Match match = new Match();
		Prediction prediction = new Prediction();
		prediction.setBucket(PredictionBucket.ELEVEN_PLUS);

		Ball[] sixLegals = {
			ball(null, 2), ball(null, 2), ball(null, 2),
			ball(null, 2), ball(null, 2), ball(null, 2)
		};
		when(predictionRepository.findByMatchAndInningsAndOverNumberAndStatus(
			match, 1, 1, PredictionStatus.PENDING
		)).thenReturn(List.of(prediction));
		when(ballRepository.findByMatchAndInningsAndOverNumberOrderBySequenceNumberAsc(
			match, 1, 1
		)).thenReturn(java.util.Arrays.stream(sixLegals).toList());

		predictionService.scoreCompletedOver(match, 1, 1);
		assertThat(prediction.getStatus()).isEqualTo(PredictionStatus.SCORED);
		assertThat(prediction.getPoints()).isEqualTo(10);

		Ball wide = ball(ExtraType.WIDE, 1);
		prediction.setStatus(PredictionStatus.SCORED);
		when(predictionRepository.findByMatchAndInningsAndOverNumberAndStatus(
			match, 1, 1, PredictionStatus.PENDING
		)).thenReturn(List.of());
		predictionService.scoreCompletedOver(match, 1, 1);

		org.mockito.Mockito.verify(predictionRepository, org.mockito.Mockito.times(1))
			.saveAll(List.of(prediction));
	}

	private Prediction leaderboardPrediction(
		User user,
		Match match,
		PredictionStatus status,
		int points
	) {
		Prediction prediction = new Prediction();
		prediction.setUser(user);
		prediction.setMatch(match);
		prediction.setStatus(status);
		prediction.setPoints(points);
		return prediction;
	}

	private Ball ball(ExtraType extraType, int runs) {
		Ball ball = new Ball();
		ball.setExtraType(extraType);
		ball.setTotalRuns(runs);
		return ball;
	}
}
