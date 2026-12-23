package com.krikbuzz.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum PredictionBucket {
	ZERO_TO_FIVE("0-5"),
	SIX_TO_TEN("6-10"),
	ELEVEN_PLUS("11+");

	private final String value;

	PredictionBucket(String value) {
		this.value = value;
	}

	@JsonValue
	public String getValue() {
		return value;
	}

	@JsonCreator
	public static PredictionBucket fromValue(String value) {
		for (PredictionBucket bucket : values()) {
			if (bucket.value.equals(value)) {
				return bucket;
			}
		}
		throw new IllegalArgumentException("Bucket must be 0-5, 6-10, or 11+");
	}
}
