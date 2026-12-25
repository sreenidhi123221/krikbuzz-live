package com.krikbuzz.repository;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

import com.krikbuzz.entity.ChatMessage;
import com.krikbuzz.entity.Match;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
	@EntityGraph(attributePaths = {"user", "match"})
	List<ChatMessage> findByMatchOrderByIdDesc(Match match, Pageable pageable);

	@EntityGraph(attributePaths = {"user", "match"})
	List<ChatMessage> findByMatchAndIdLessThanOrderByIdDesc(
		Match match,
		Long beforeId,
		Pageable pageable
	);
}
