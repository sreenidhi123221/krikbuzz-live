package com.krikbuzz.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.MatchStatus;
import com.krikbuzz.repository.MatchRepository;

import jakarta.persistence.EntityNotFoundException;

@Service
public class MatchService {

	private final MatchRepository matchRepository;

	public MatchService(MatchRepository matchRepository) {
		this.matchRepository = matchRepository;
	}

	public List<Match> getAllMatches() {
		return matchRepository.findAll();
	}

	public List<Match> getMatchesByStatus(MatchStatus status) {
		return matchRepository.findByStatus(status);
	}

	public Match getMatchById(Long id) {
		return matchRepository.findById(id)
			.orElseThrow(() -> new EntityNotFoundException("Match not found with id: " + id));
	}
}
