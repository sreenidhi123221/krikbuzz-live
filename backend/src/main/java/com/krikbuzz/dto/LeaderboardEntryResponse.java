package com.krikbuzz.dto;

public record LeaderboardEntryResponse(
	int rank,
	String displayName,
	int totalPoints,
	int scoredPredictions
) {
}
