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
	name = "balls",
	uniqueConstraints = @UniqueConstraint(
		name = "uk_ball_match_sequence",
		columnNames = {"match_id", "sequence_number"}
	)
)
public class Ball {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "match_id", nullable = false)
	private Match match;

	@Column(name = "sequence_number", nullable = false)
	private int sequenceNumber;

	@Column(nullable = false)
	private int innings;

	@Column(name = "over_number", nullable = false)
	private int overNumber;

	@Column(name = "ball_number", nullable = false)
	private int ballNumber;

	@Column(name = "batsman_runs", nullable = false)
	private int batsmanRuns;

	@Column(name = "extra_runs", nullable = false)
	private int extraRuns;

	@Column(name = "total_runs", nullable = false)
	private int totalRuns;

	@Column(nullable = false)
	private boolean wicket;

	@Enumerated(EnumType.STRING)
	@Column(name = "extra_type", length = 20)
	private ExtraType extraType;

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

	public Match getMatch() {
		return match;
	}

	public void setMatch(Match match) {
		this.match = match;
	}

	public int getSequenceNumber() {
		return sequenceNumber;
	}

	public void setSequenceNumber(int sequenceNumber) {
		this.sequenceNumber = sequenceNumber;
	}

	public int getInnings() {
		return innings;
	}

	public void setInnings(int innings) {
		this.innings = innings;
	}

	public int getOverNumber() {
		return overNumber;
	}

	public void setOverNumber(int overNumber) {
		this.overNumber = overNumber;
	}

	public int getBallNumber() {
		return ballNumber;
	}

	public void setBallNumber(int ballNumber) {
		this.ballNumber = ballNumber;
	}

	public int getBatsmanRuns() {
		return batsmanRuns;
	}

	public void setBatsmanRuns(int batsmanRuns) {
		this.batsmanRuns = batsmanRuns;
	}

	public int getExtraRuns() {
		return extraRuns;
	}

	public void setExtraRuns(int extraRuns) {
		this.extraRuns = extraRuns;
	}

	public int getTotalRuns() {
		return totalRuns;
	}

	public void setTotalRuns(int totalRuns) {
		this.totalRuns = totalRuns;
	}

	public boolean isWicket() {
		return wicket;
	}

	public void setWicket(boolean wicket) {
		this.wicket = wicket;
	}

	public ExtraType getExtraType() {
		return extraType;
	}

	public void setExtraType(ExtraType extraType) {
		this.extraType = extraType;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}
}
