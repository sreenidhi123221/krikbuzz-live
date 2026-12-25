package com.krikbuzz;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.krikbuzz.dto.ChatMessageRequest;
import com.krikbuzz.dto.ChatMessageResponse;
import com.krikbuzz.entity.ChatMessage;
import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.MatchStatus;
import com.krikbuzz.entity.Role;
import com.krikbuzz.entity.User;
import com.krikbuzz.repository.ChatMessageRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.repository.UserRepository;
import com.krikbuzz.service.ChatModerationService;
import com.krikbuzz.service.ChatService;
import com.krikbuzz.websocket.ChatBroadcastService;

@SpringBootTest
class ChatTransactionTest {

	@Autowired private ChatService chatService;
	@Autowired private MatchRepository matchRepository;
	@Autowired private UserRepository userRepository;
	@Autowired private ChatMessageRepository chatMessageRepository;
	@Autowired private PlatformTransactionManager transactionManager;
	@MockitoBean private ChatModerationService moderationService;
	@MockitoBean private ChatBroadcastService chatBroadcastService;

	private Match match;
	private User user;

	@BeforeEach
	void setUp() throws Exception {
		chatMessageRepository.deleteAll();
		matchRepository.deleteAll();
		userRepository.deleteAll();

		user = new User();
		user.setName("Transaction Fan");
		user.setEmail("transaction-fan@example.com");
		user.setPassword("unused");
		user.setRole(Role.FAN);
		user = userRepository.saveAndFlush(user);

		match = new Match();
		match.setTeamA("India");
		match.setTeamB("Australia");
		match.setStatus(MatchStatus.LIVE);
		match.setCurrentInnings(1);
		match.setTotalRuns(0);
		match.setTotalWickets(0);
		match.setLegalBallsBowled(0);
		match = matchRepository.saveAndFlush(match);

		SecurityContextHolder.getContext().setAuthentication(
			new UsernamePasswordAuthenticationToken(
				user.getEmail(),
				null,
				List.of()
			)
		);
		when(moderationService.isAllowed(anyString())).thenReturn(true);
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void sendOutsideHttpMapsLazyRelationshipsAndCommitsBeforeOneBroadcast() {
		ChatMessageResponse response = chatService.sendMessage(
			match.getId(),
			new ChatMessageRequest("Outside HTTP")
		);

		assertThat(response.matchId()).isEqualTo(match.getId());
		assertThat(response.displayName()).isEqualTo("Transaction Fan");
		assertThat(response.text()).isEqualTo("Outside HTTP");
		assertThat(response.timestamp()).isNotNull();
		assertThat(chatMessageRepository.count()).isEqualTo(1);
		verify(chatBroadcastService).broadcast(response);
	}

	@Test
	void rolledBackTransactionDoesNotBroadcast() {
		TransactionTemplate template = new TransactionTemplate(transactionManager);

		template.executeWithoutResult(status -> {
			chatService.sendMessage(match.getId(), new ChatMessageRequest("Rollback me"));
			status.setRollbackOnly();
		});

		assertThat(chatMessageRepository.count()).isEqualTo(0);
		verifyNoInteractions(chatBroadcastService);
	}

	@Test
	void failedDatabaseSaveReleasesOnlyItsOwnReservation() {
		MatchRepository matchRepo = org.mockito.Mockito.mock(MatchRepository.class);
		UserRepository userRepo = org.mockito.Mockito.mock(UserRepository.class);
		ChatMessageRepository chatRepo = org.mockito.Mockito.mock(ChatMessageRepository.class);
		ChatModerationService moderation = org.mockito.Mockito.mock(ChatModerationService.class);
		ChatBroadcastService broadcast = org.mockito.Mockito.mock(ChatBroadcastService.class);
		when(moderation.isAllowed(anyString())).thenReturn(true);

		User unitUser = new User();
		setId(unitUser, 1L);
		unitUser.setName("Unit Fan");
		unitUser.setEmail("unit-fan@example.com");

		Match unitMatch = new Match();
		setId(unitMatch, 10L);
		when(matchRepo.findById(10L)).thenReturn(java.util.Optional.of(unitMatch));
		when(userRepo.findByEmail(unitUser.getEmail())).thenReturn(java.util.Optional.of(unitUser));
		SecurityContextHolder.getContext().setAuthentication(
			new UsernamePasswordAuthenticationToken(unitUser.getEmail(), null, List.of())
		);
		AtomicInteger saveAttempt = new AtomicInteger();
		when(chatRepo.saveAndFlush(any(ChatMessage.class)))
			.thenAnswer(invocation -> {
				int attempt = saveAttempt.incrementAndGet();
				if (attempt == 2) {
					throw new RuntimeException("database failure");
				}
				ChatMessage message = invocation.getArgument(0);
				setId(message, 100L);
				return message;
			});

		ChatService unitService = new ChatService(
			matchRepo,
			userRepo,
			chatRepo,
			moderation,
			broadcast
		);

		unitService.sendMessage(10L, new ChatMessageRequest("Accepted"));
		assertThatThrownBy(() ->
			unitService.sendMessage(10L, new ChatMessageRequest("Failed"))
		).isInstanceOf(RuntimeException.class);

		for (int i = 0; i < 4; i++) {
			unitService.sendMessage(10L, new ChatMessageRequest("Message " + i));
		}
		assertThatThrownBy(() ->
			unitService.sendMessage(10L, new ChatMessageRequest("Too many"))
		).isInstanceOf(ChatService.ChatRateLimitException.class);
	}

	private void setId(Object entity, Long id) throws RuntimeException {
		try {
			Field field = entity.getClass().getDeclaredField("id");
			field.setAccessible(true);
			field.set(entity, id);
		} catch (ReflectiveOperationException exception) {
			throw new RuntimeException(exception);
		}
	}
}
