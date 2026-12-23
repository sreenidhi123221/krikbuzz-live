package com.krikbuzz.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.Match;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.websocket.BallBroadcastService;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import jakarta.persistence.EntityNotFoundException;

@Service
public class BallService {

	private final MatchService matchService;
	private final BallRepository ballRepository;
	private final BallBroadcastService ballBroadcastService;
	private final PredictionService predictionService;
	private final MatchRepository matchRepository;

	public BallService(
		MatchService matchService,
		BallRepository ballRepository,
		BallBroadcastService ballBroadcastService,
		PredictionService predictionService,
		MatchRepository matchRepository
	) {
		this.matchService = matchService;
		this.ballRepository = ballRepository;
		this.ballBroadcastService = ballBroadcastService;
		this.predictionService = predictionService;
		this.matchRepository = matchRepository;
	}

	public List<Ball> getBallsAfterSequenceNumber(Long matchId, int since) {
		Match match = matchService.getMatchById(matchId);
		return ballRepository.findByMatchAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(
			match,
			since
		);
	}

	@Transactional
	public Ball saveBall(Ball ball) {
		Match lockedMatch = matchRepository.findByIdForUpdate(ball.getMatch().getId())
			.orElseThrow(() -> new EntityNotFoundException("Match not found"));
		ball.setMatch(lockedMatch);

		Ball savedBall = ballRepository.saveAndFlush(ball);
		ballBroadcastService.broadcast(savedBall);
		Runnable scoringTask = () -> {
			try {
				predictionService.scoreCompletedOver(
					savedBall.getMatch(),
					savedBall.getInnings(),
					savedBall.getOverNumber()
				);
			} catch (RuntimeException ignored) {
				// Scoring is best-effort and must not affect the live delivery.
			}
		};
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(
				new TransactionSynchronization() {
					@Override
					public void afterCommit() {
						scoringTask.run();
					}
				}
			);
		} else {
			scoringTask.run();
		}
		return savedBall;
	}
}
