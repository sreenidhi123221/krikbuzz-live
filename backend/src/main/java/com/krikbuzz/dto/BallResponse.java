package com.krikbuzz.dto;

import java.time.LocalDateTime;

import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.ExtraType;

public record BallResponse(
	Long id,
	int sequenceNumber,
	int innings,
	int overNumber,
	int ballNumber,
	int batsmanRuns,
	int extraRuns,
	int totalRuns,
	boolean wicket,
	ExtraType extraType,
	LocalDateTime createdAt
) {
	public static BallResponse fromEntity(Ball ball) {
		return new BallResponse(
			ball.getId(),
			ball.getSequenceNumber(),
			ball.getInnings(),
			ball.getOverNumber(),
			ball.getBallNumber(),
			ball.getBatsmanRuns(),
			ball.getExtraRuns(),
			ball.getTotalRuns(),
			ball.isWicket(),
			ball.getExtraType(),
			ball.getCreatedAt()
		);
	}
}
