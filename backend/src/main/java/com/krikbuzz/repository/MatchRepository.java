package com.krikbuzz.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.MatchStatus;

@Repository
public interface MatchRepository extends JpaRepository<Match, Long> {

	List<Match> findByStatus(MatchStatus status);

	List<Match> findByStatusOrderByCreatedAtDesc(MatchStatus status);
}
