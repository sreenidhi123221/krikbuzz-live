package com.krikbuzz.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
	name = "predictions",
	uniqueConstraints = @UniqueConstraint(
		name = "uk_prediction_user_match_innings_over",
		columnNames = {"user_id", "match_id", "innings", "over_number"}
	)
)
public class Prediction {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "match_id", nullable = false)
	private Match match;

	@Column(nullable = false)
	private int innings;

	@Column(name = "over_number", nullable = false)
	private int overNumber;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private PredictionBucket bucket;

	@Column(nullable = false)
	private int points;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private PredictionStatus status = PredictionStatus.PENDING;

	@Column(name = "submitted_at", nullable = false, updatable = false)
	private LocalDateTime submittedAt;

	@Column(name = "scored_at")
	private LocalDateTime scoredAt;

	@PrePersist
	void onCreate() {
		if (submittedAt == null) {
			submittedAt = LocalDateTime.now();
		}
	}

	public Long getId() { return id; }
	public User getUser() { return user; }
	public void setUser(User user) { this.user = user; }
	public Match getMatch() { return match; }
	public void setMatch(Match match) { this.match = match; }
	public int getInnings() { return innings; }
	public void setInnings(int innings) { this.innings = innings; }
	public int getOverNumber() { return overNumber; }
	public void setOverNumber(int overNumber) { this.overNumber = overNumber; }
	public PredictionBucket getBucket() { return bucket; }
	public void setBucket(PredictionBucket bucket) { this.bucket = bucket; }
	public int getPoints() { return points; }
	public void setPoints(int points) { this.points = points; }
	public PredictionStatus getStatus() { return status; }
	public void setStatus(PredictionStatus status) { this.status = status; }
	public LocalDateTime getSubmittedAt() { return submittedAt; }
	public LocalDateTime getScoredAt() { return scoredAt; }
	public void setScoredAt(LocalDateTime scoredAt) { this.scoredAt = scoredAt; }
}
