package com.krikbuzz.dto;

import java.time.LocalDateTime;

import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.MatchStatus;

public record MatchResponse(
	Long id,
	String teamA,
	String teamB,
	MatchStatus status,
	Integer currentInnings,
	int totalRuns,
	int totalWickets,
	int legalBallsBowled,
	LocalDateTime createdAt
) {
	public static MatchResponse fromEntity(Match match) {
		return new MatchResponse(
			match.getId(),
			match.getTeamA(),
			match.getTeamB(),
			match.getStatus(),
			match.getCurrentInnings(),
			match.getTotalRuns(),
			match.getTotalWickets(),
			match.getLegalBallsBowled(),
			match.getCreatedAt()
		);
	}
}
