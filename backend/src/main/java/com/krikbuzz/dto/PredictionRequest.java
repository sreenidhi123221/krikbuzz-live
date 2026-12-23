package com.krikbuzz.dto;

import com.krikbuzz.entity.PredictionBucket;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record PredictionRequest(
	@NotNull(message = "Innings is required")
	@Min(value = 1, message = "Innings must be 1 or 2")
	@Max(value = 2, message = "Innings must be 1 or 2")
	Integer innings,

	@NotNull(message = "Over is required")
	@Min(value = 1, message = "Over must be between 1 and 20")
	@Max(value = 20, message = "Over must be between 1 and 20")
	Integer over,

	@NotNull(message = "Bucket is required")
	PredictionBucket bucket
) {}
