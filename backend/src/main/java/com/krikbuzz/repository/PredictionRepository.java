package com.krikbuzz.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.Prediction;
import com.krikbuzz.entity.PredictionStatus;
import com.krikbuzz.entity.User;

public interface PredictionRepository extends JpaRepository<Prediction, Long> {
	Optional<Prediction> findByUserAndMatchAndInningsAndOverNumber(
		User user,
		Match match,
		int innings,
		int overNumber
	);

	List<Prediction> findByMatchAndInningsAndOverNumberAndStatus(
		Match match,
		int innings,
		int overNumber,
		PredictionStatus status
	);

	List<Prediction> findByMatch(Match match);
}
