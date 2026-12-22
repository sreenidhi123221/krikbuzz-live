package com.krikbuzz.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.krikbuzz.dto.MatchResponse;
import com.krikbuzz.entity.MatchStatus;
import com.krikbuzz.service.MatchService;

import jakarta.persistence.EntityNotFoundException;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

	private final MatchService matchService;

	public MatchController(MatchService matchService) {
		this.matchService = matchService;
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

	@ExceptionHandler(EntityNotFoundException.class)
	public ResponseEntity<Map<String, String>> handleMatchNotFound(EntityNotFoundException exception) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND)
			.body(Map.of("error", "Match not found"));
	}
}
