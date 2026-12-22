package com.krikbuzz.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.Match;
import com.krikbuzz.repository.BallRepository;

@Service
public class BallService {

	private final MatchService matchService;
	private final BallRepository ballRepository;

	public BallService(MatchService matchService, BallRepository ballRepository) {
		this.matchService = matchService;
		this.ballRepository = ballRepository;
	}

	public List<Ball> getBallsAfterSequenceNumber(Long matchId, int since) {
		Match match = matchService.getMatchById(matchId);
		return ballRepository.findByMatchAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(
			match,
			since
		);
	}
}
