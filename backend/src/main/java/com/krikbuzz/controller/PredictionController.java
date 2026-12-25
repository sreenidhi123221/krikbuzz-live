package com.krikbuzz.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.krikbuzz.dto.PredictionRequest;
import com.krikbuzz.dto.PredictionResponse;
import com.krikbuzz.dto.LeaderboardEntryResponse;
import com.krikbuzz.service.PredictionService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/matches")
public class PredictionController {

	private final PredictionService predictionService;

	public PredictionController(PredictionService predictionService) {
		this.predictionService = predictionService;
	}

	@PostMapping("/{id}/predictions")
	public ResponseEntity<PredictionResponse> submit(
		@PathVariable Long id,
		@Valid @RequestBody PredictionRequest request
	) {
		PredictionResponse response = predictionService.submit(id, request);
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	@GetMapping("/{id}/leaderboard")
	public List<LeaderboardEntryResponse> getLeaderboard(@PathVariable Long id) {
		return predictionService.getLeaderboard(id);
	}
}
