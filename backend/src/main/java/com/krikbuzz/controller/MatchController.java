package com.krikbuzz.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

import com.krikbuzz.dto.BallResponse;
import com.krikbuzz.dto.MatchResponse;
import com.krikbuzz.entity.MatchStatus;
import com.krikbuzz.service.BallService;
import com.krikbuzz.service.MatchService;
import com.krikbuzz.service.MatchSimulatorService;

import jakarta.persistence.EntityNotFoundException;
import java.util.Optional;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

	private final MatchService matchService;
	private final BallService ballService;
	private final Optional<MatchSimulatorService> matchSimulatorService;

	public MatchController(
		MatchService matchService,
		BallService ballService,
		Optional<MatchSimulatorService> matchSimulatorService
	) {
		this.matchService = matchService;
		this.ballService = ballService;
		this.matchSimulatorService = matchSimulatorService;
	}

	@GetMapping
	public List<MatchResponse> getMatches(@RequestParam(required = false) MatchStatus status) {
		List<com.krikbuzz.entity.Match> matches = status == null
			? matchService.getAllMatches()
			: matchService.getMatchesByStatus(status);

		return matches.stream()
			.map(MatchResponse::fromEntity)
			.toList();
	}

	@GetMapping("/{id}")
	public MatchResponse getMatchById(@PathVariable Long id) {
		return MatchResponse.fromEntity(matchService.getMatchById(id));
	}

	@GetMapping("/{id}/balls")
	public Map<String, List<BallResponse>> getBalls(
		@PathVariable Long id,
		@RequestParam(defaultValue = "0") int since
	) {
		List<BallResponse> balls = ballService.getBallsAfterSequenceNumber(id, since).stream()
			.map(BallResponse::fromEntity)
			.toList();

		return Map.of("balls", balls);
	}

	@PostMapping("/{id}/simulate")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<Map<String, Object>> simulateMatch(@PathVariable Long id) {
		com.krikbuzz.entity.Match match = matchService.getMatchById(id);
		if (matchSimulatorService.isEmpty()) {
			return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
				.body(Map.of("error", "Match simulator is not enabled"));
		}

		matchSimulatorService.orElseThrow().generateDelivery(match);
		return ResponseEntity.ok(Map.of(
			"matchId", match.getId(),
			"status", "simulation-triggered"
		));
	}

	@ExceptionHandler(EntityNotFoundException.class)
	public ResponseEntity<Map<String, String>> handleMatchNotFound(EntityNotFoundException exception) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND)
			.body(Map.of("error", "Match not found"));
	}
}
