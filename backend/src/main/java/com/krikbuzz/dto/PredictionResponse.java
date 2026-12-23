package com.krikbuzz.dto;

import java.time.LocalDateTime;

import com.krikbuzz.entity.Prediction;
import com.krikbuzz.entity.PredictionBucket;
import com.krikbuzz.entity.PredictionStatus;

public record PredictionResponse(
	Long id,
	Long matchId,
	int innings,
	int over,
	PredictionBucket bucket,
	int points,
	PredictionStatus status,
	LocalDateTime submittedAt,
	LocalDateTime scoredAt
) {
	public static PredictionResponse fromEntity(Prediction prediction) {
		return new PredictionResponse(
			prediction.getId(),
			prediction.getMatch().getId(),
			prediction.getInnings(),
			prediction.getOverNumber(),
			prediction.getBucket(),
			prediction.getPoints(),
			prediction.getStatus(),
			prediction.getSubmittedAt(),
			prediction.getScoredAt()
		);
	}
}
