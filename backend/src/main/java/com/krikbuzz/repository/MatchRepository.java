package com.krikbuzz.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.Optional;

import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.MatchStatus;

@Repository
public interface MatchRepository extends JpaRepository<Match, Long> {

	List<Match> findByStatus(MatchStatus status);

	List<Match> findByStatusOrderByCreatedAtDesc(MatchStatus status);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@org.springframework.data.jpa.repository.Query("select m from Match m where m.id = ?1")
	Optional<Match> findByIdForUpdate(Long id);
}
