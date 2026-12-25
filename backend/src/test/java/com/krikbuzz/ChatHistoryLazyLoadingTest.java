package com.krikbuzz;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.krikbuzz.entity.ChatMessage;
import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.MatchStatus;
import com.krikbuzz.entity.Role;
import com.krikbuzz.entity.User;
import com.krikbuzz.repository.ChatMessageRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.repository.UserRepository;
import com.krikbuzz.service.ChatService;

@SpringBootTest
class ChatHistoryLazyLoadingTest {

	@Autowired private ChatMessageRepository chatMessageRepository;
	@Autowired private MatchRepository matchRepository;
	@Autowired private UserRepository userRepository;
	@Autowired private ChatService chatService;

	@BeforeEach
	void cleanUp() {
		chatMessageRepository.deleteAll();
		matchRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	void historyMapsLazyUserAndMatchWithoutAnEnclosingTestTransaction() {
		User user = new User();
		user.setName("Lazy Fan");
		user.setEmail("lazy-fan@example.com");
		user.setPassword("unused");
		user.setRole(Role.FAN);
		user = userRepository.saveAndFlush(user);

		Match match = new Match();
		match.setTeamA("India");
		match.setTeamB("Australia");
		match.setStatus(MatchStatus.LIVE);
		match.setCurrentInnings(1);
		match.setTotalRuns(0);
		match.setTotalWickets(0);
		match.setLegalBallsBowled(0);
		match = matchRepository.saveAndFlush(match);

		ChatMessage message = new ChatMessage();
		message.setMatch(match);
		message.setUser(user);
		message.setText("Lazy safe");
		chatMessageRepository.saveAndFlush(message);
		Long matchId = match.getId();

		assertThat(chatService.getHistory(matchId, 50, null))
			.singleElement()
			.satisfies(response -> {
				assertThat(response.matchId()).isEqualTo(matchId);
				assertThat(response.displayName()).isEqualTo("Lazy Fan");
				assertThat(response.text()).isEqualTo("Lazy safe");
			});
	}
}
