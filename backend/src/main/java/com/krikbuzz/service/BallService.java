package com.krikbuzz.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.Match;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.websocket.BallBroadcastService;

@Service
public class BallService {

	private final MatchService matchService;
	private final BallRepository ballRepository;
	private final BallBroadcastService ballBroadcastService;

	public BallService(
		MatchService matchService,
		BallRepository ballRepository,
		BallBroadcastService ballBroadcastService
	) {
		this.matchService = matchService;
		this.ballRepository = ballRepository;
		this.ballBroadcastService = ballBroadcastService;
	}

	public List<Ball> getBallsAfterSequenceNumber(Long matchId, int since) {
		Match match = matchService.getMatchById(matchId);
		return ballRepository.findByMatchAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(
			match,
			since
		);
	}

	public Ball saveBall(Ball ball) {
		Ball savedBall = ballRepository.saveAndFlush(ball);
		ballBroadcastService.broadcast(savedBall);
		return savedBall;
	}
}
