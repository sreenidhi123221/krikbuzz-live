package com.krikbuzz.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import com.krikbuzz.dto.PredictionRequest;
import com.krikbuzz.dto.PredictionResponse;
import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.ExtraType;
import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.MatchStatus;
import com.krikbuzz.entity.Prediction;
import com.krikbuzz.entity.PredictionBucket;
import com.krikbuzz.entity.PredictionStatus;
import com.krikbuzz.entity.User;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.repository.PredictionRepository;
import com.krikbuzz.repository.UserRepository;

import jakarta.persistence.EntityNotFoundException;

@Service
public class PredictionService {

	private final MatchRepository matchRepository;
	private final PredictionRepository predictionRepository;
	private final BallRepository ballRepository;
	private final UserRepository userRepository;

	public PredictionService(
		MatchRepository matchRepository,
		PredictionRepository predictionRepository,
		BallRepository ballRepository,
		UserRepository userRepository
	) {
		this.matchRepository = matchRepository;
		this.predictionRepository = predictionRepository;
		this.ballRepository = ballRepository;
		this.userRepository = userRepository;
	}

	@Transactional
	public PredictionResponse submit(Long matchId, PredictionRequest request) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated()
			|| "anonymousUser".equals(authentication.getPrincipal())) {
			throw new AuthenticationRequiredException("Authentication is required");
		}

		User user = userRepository.findByEmail(authentication.getName())
			.orElseThrow(() -> new EntityNotFoundException("Authenticated user not found"));

		Match match = matchRepository.findByIdForUpdate(matchId)
			.orElseThrow(() -> new EntityNotFoundException("Match not found"));

		validateOverLock(match, request.innings(), request.over());

		if (predictionRepository.findByUserAndMatchAndInningsAndOverNumber(
			user,
			match,
			request.innings(),
			request.over()
		).isPresent()) {
			throw new DuplicatePredictionException("Prediction already submitted for this over");
		}

		Prediction prediction = new Prediction();
		prediction.setUser(user);
		prediction.setMatch(match);
		prediction.setInnings(request.innings());
		prediction.setOverNumber(request.over());
		prediction.setBucket(request.bucket());
		prediction.setPoints(0);
		prediction.setStatus(PredictionStatus.PENDING);

		try {
			Prediction saved = predictionRepository.saveAndFlush(prediction);
			return PredictionResponse.fromEntity(saved);
		} catch (DataIntegrityViolationException exception) {
			throw new DuplicatePredictionException("Prediction already submitted for this over");
		}
	}

	private void validateOverLock(Match match, int innings, int over) {
		if (match.getStatus() == MatchStatus.COMPLETED) {
			throw new InvalidPredictionException("Predictions are closed for a completed match");
		}

		int currentInnings = match.getCurrentInnings();
		if (innings < currentInnings) {
			throw new InvalidPredictionException("Cannot predict a past innings");
		}
		if (innings > currentInnings) {
			throw new InvalidPredictionException("Cannot predict a future innings");
		}

		int currentOver = (match.getLegalBallsBowled() / 6) + 1;
		if (over < currentOver
			|| ballRepository.existsByMatchAndInningsAndOverNumber(match, innings, over)) {
			throw new PredictionLockedException("Predictions for this over are locked");
		}
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void scoreCompletedOver(Match match, int innings, int over) {
		List<Prediction> predictions = predictionRepository
			.findByMatchAndInningsAndOverNumberAndStatus(
				match,
				innings,
				over,
				PredictionStatus.PENDING
			);
		if (predictions.isEmpty()) {
			return;
		}

		List<Ball> balls = ballRepository.findByMatchAndInningsAndOverNumberOrderBySequenceNumberAsc(
			match,
			innings,
			over
		);
		int legalBalls = 0;
		int actualRuns = 0;
		for (Ball ball : balls) {
			actualRuns += ball.getTotalRuns();
			if (ball.getExtraType() != ExtraType.WIDE
				&& ball.getExtraType() != ExtraType.NO_BALL) {
				legalBalls++;
			}
		}
		if (legalBalls < 6) {
			return;
		}

		PredictionBucket actualBucket = bucketForRuns(actualRuns);
		LocalDateTime now = LocalDateTime.now();
		for (Prediction prediction : predictions) {
			prediction.setPoints(pointsFor(prediction.getBucket(), actualBucket));
			prediction.setStatus(PredictionStatus.SCORED);
			prediction.setScoredAt(now);
		}
		predictionRepository.saveAll(predictions);
	}

	static PredictionBucket bucketForRuns(int runs) {
		if (runs <= 5) {
			return PredictionBucket.ZERO_TO_FIVE;
		}
		if (runs <= 10) {
			return PredictionBucket.SIX_TO_TEN;
		}
		return PredictionBucket.ELEVEN_PLUS;
	}

	static int pointsFor(PredictionBucket predicted, PredictionBucket actual) {
		if (predicted == actual) {
			return 10;
		}
		if (predicted == PredictionBucket.SIX_TO_TEN
			&& actual != PredictionBucket.SIX_TO_TEN) {
			return 3;
		}
		if (actual == PredictionBucket.SIX_TO_TEN
			&& predicted != PredictionBucket.SIX_TO_TEN) {
			return 3;
		}
		return 0;
	}

	public static class AuthenticationRequiredException extends RuntimeException {
		public AuthenticationRequiredException(String message) { super(message); }
	}
	public static class InvalidPredictionException extends RuntimeException {
		public InvalidPredictionException(String message) { super(message); }
	}
	public static class PredictionLockedException extends RuntimeException {
		public PredictionLockedException(String message) { super(message); }
	}
	public static class DuplicatePredictionException extends RuntimeException {
		public DuplicatePredictionException(String message) { super(message); }
	}
}
