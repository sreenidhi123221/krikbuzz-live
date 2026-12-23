package com.krikbuzz.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.Match;

@Repository
public interface BallRepository extends JpaRepository<Ball, Long> {

	List<Ball> findByMatchOrderBySequenceNumberAsc(Match match);

	List<Ball> findByMatchAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(
		Match match,
		int sequenceNumber
	);

	Optional<Ball> findByMatchAndSequenceNumber(Match match, int sequenceNumber);

	List<Ball> findByMatchAndInningsAndOverNumberOrderBySequenceNumberAsc(
		Match match,
		int innings,
		int overNumber
	);

	boolean existsByMatchAndInningsAndOverNumber(
		Match match,
		int innings,
		int overNumber
	);
}
