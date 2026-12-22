package com.krikbuzz.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "matches")
public class Match {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "team_a", nullable = false, length = 100)
	private String teamA;

	@Column(name = "team_b", nullable = false, length = 100)
	private String teamB;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private MatchStatus status = MatchStatus.SCHEDULED;

	@Column(name = "current_innings")
	private Integer currentInnings = 1;

	@Column(name = "total_runs", nullable = false)
	private int totalRuns;

	@Column(name = "total_wickets", nullable = false)
	private int totalWickets;

	@Column(name = "legal_balls_bowled", nullable = false)
	private int legalBallsBowled;

	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@PrePersist
	void onCreate() {
		if (createdAt == null) {
			createdAt = LocalDateTime.now();
		}
	}

	public Long getId() {
		return id;
	}

	public String getTeamA() {
		return teamA;
	}

	public void setTeamA(String teamA) {
		this.teamA = teamA;
	}

	public String getTeamB() {
		return teamB;
	}

	public void setTeamB(String teamB) {
		this.teamB = teamB;
	}

	public MatchStatus getStatus() {
		return status;
	}

	public void setStatus(MatchStatus status) {
		this.status = status;
	}

	public Integer getCurrentInnings() {
		return currentInnings;
	}

	public void setCurrentInnings(Integer currentInnings) {
		this.currentInnings = currentInnings;
	}

	public int getTotalRuns() {
		return totalRuns;
	}

	public void setTotalRuns(int totalRuns) {
		this.totalRuns = totalRuns;
	}

	public int getTotalWickets() {
		return totalWickets;
	}

	public void setTotalWickets(int totalWickets) {
		this.totalWickets = totalWickets;
	}

	public int getLegalBallsBowled() {
		return legalBallsBowled;
	}

	public void setLegalBallsBowled(int legalBallsBowled) {
		this.legalBallsBowled = legalBallsBowled;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}
}
