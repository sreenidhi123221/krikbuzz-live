package com.krikbuzz;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.MatchStatus;
import com.krikbuzz.entity.ChatMessage;
import com.krikbuzz.entity.User;
import com.krikbuzz.entity.Role;
import com.krikbuzz.dto.ChatMessageResponse;
import com.krikbuzz.repository.ChatMessageRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.repository.UserRepository;
import com.krikbuzz.service.ChatModerationService;
import com.krikbuzz.service.AiChatModerationService.ModerationUnavailableException;
import com.krikbuzz.websocket.ChatBroadcastService;
import com.krikbuzz.service.ChatService;

@SpringBootTest
class ChatIntegrationTest {

	@Autowired private WebApplicationContext applicationContext;
	@Autowired private MatchRepository matchRepository;
	@Autowired private ChatMessageRepository chatMessageRepository;
	@Autowired private UserRepository userRepository;
	@Autowired private ChatService chatService;
	@MockitoBean private ChatModerationService moderationService;
	@MockitoBean private ChatBroadcastService chatBroadcastService;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(applicationContext)
			.apply(springSecurity())
			.build();
		chatMessageRepository.deleteAll();
		matchRepository.deleteAll();
		userRepository.deleteAll();
		when(moderationService.isAllowed(anyString())).thenReturn(true);
	}

	@Test
	void authenticatedSubmissionPersistsAndUnknownMatchIsRejected() throws Exception {
		String token = signupAndLogin("chat-user@example.com");
		Match match = createMatch();

		mockMvc.perform(post("/api/matches/" + match.getId() + "/chat")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"text":"Hello fans"}
					"""))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").exists())
			.andExpect(jsonPath("$.matchId").value(match.getId()))
			.andExpect(jsonPath("$.displayName").exists())
			.andExpect(jsonPath("$.text").value("Hello fans"))
			.andExpect(jsonPath("$.timestamp").exists());

		assertThat(chatMessageRepository.count()).isEqualTo(1);
		verify(chatBroadcastService).broadcast(org.mockito.ArgumentMatchers.any(ChatMessageResponse.class));

		mockMvc.perform(post("/api/matches/999999/chat")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"text":"Unknown match"}
					"""))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error").value("Match not found"));
	}

	@Test
	void unauthenticatedAndInvalidMessagesAreRejected() throws Exception {
		Match match = createMatch();

		mockMvc.perform(post("/api/matches/" + match.getId() + "/chat")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"text":"Hello"}
					"""))
			.andExpect(status().isUnauthorized());

		mockMvc.perform(get("/api/matches/" + match.getId() + "/chat"))
			.andExpect(status().isUnauthorized());

		String token = signupAndLogin("chat-validation@example.com");
		mockMvc.perform(post("/api/matches/" + match.getId() + "/chat")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"text":"   "}
					"""))
			.andExpect(status().isBadRequest());

		mockMvc.perform(post("/api/matches/" + match.getId() + "/chat")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"text":"%s"}
					""".formatted("x".repeat(1001))))
			.andExpect(status().isBadRequest());
	}

	@Test
	void rateLimitIsPerUserAndAppliesAcrossMatchIds() throws Exception {
		String firstToken = signupAndLogin("chat-limit-first@example.com");
		String secondToken = signupAndLogin("chat-limit-second@example.com");
		Match firstMatch = createMatch();
		Match secondMatch = createMatch();

		for (int i = 1; i <= 5; i++) {
			Match target = i % 2 == 0 ? secondMatch : firstMatch;
			mockMvc.perform(post("/api/matches/" + target.getId() + "/chat")
					.header("Authorization", "Bearer " + firstToken)
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"text":"Message %d"}
						""".formatted(i)))
				.andExpect(status().isCreated());
		}

		mockMvc.perform(post("/api/matches/" + secondMatch.getId() + "/chat")
				.header("Authorization", "Bearer " + firstToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"text":"Sixth message"}
					"""))
			.andExpect(status().isTooManyRequests());

		mockMvc.perform(post("/api/matches/" + firstMatch.getId() + "/chat")
				.header("Authorization", "Bearer " + secondToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"text":"Second user message"}
					"""))
			.andExpect(status().isCreated());
	}

	@Test
	void historyIsChronologicalAndLimited() throws Exception {
		String token = signupAndLogin("chat-history@example.com");
		Match match = createMatch();

		for (int i = 1; i <= 4; i++) {
			mockMvc.perform(post("/api/matches/" + match.getId() + "/chat")
					.header("Authorization", "Bearer " + token)
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"text":"Message %d"}
						""".formatted(i)))
				.andExpect(status().isCreated());
		}

		mockMvc.perform(get("/api/matches/" + match.getId() + "/chat")
				.param("limit", "2")
				.header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.length()").value(2))
			.andExpect(jsonPath("$[0].text").value("Message 3"))
			.andExpect(jsonPath("$[1].text").value("Message 4"));
	}

	@Test
	void moderationRejectionDoesNotPersistOrBroadcast() throws Exception {
		String token = signupAndLogin("chat-moderation@example.com");
		Match match = createMatch();
		when(moderationService.isAllowed("Blocked message")).thenReturn(false);

		mockMvc.perform(post("/api/matches/" + match.getId() + "/chat")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"text":"Blocked message"}
					"""))
			.andExpect(status().isUnprocessableEntity())
			.andExpect(jsonPath("$.error").exists());

		assertThat(chatMessageRepository.count()).isEqualTo(0);
		verifyNoInteractions(chatBroadcastService);
	}

	@Test
	void stableCursorPaginationHandlesEqualTimestamps() {
		Match match = createMatch();
		User user = new User();
		user.setName("Cursor Fan");
		user.setEmail("cursor-fan@example.com");
		user.setPassword("unused");
		user.setRole(Role.FAN);
		user = userRepository.saveAndFlush(user);

		LocalDateTime equalTimestamp = LocalDateTime.of(2026, 1, 1, 12, 0);
		for (int i = 1; i <= 5; i++) {
			ChatMessage message = new ChatMessage();
			message.setMatch(match);
			message.setUser(user);
			message.setText("Message " + i);
			try {
				java.lang.reflect.Field createdAt = ChatMessage.class.getDeclaredField("createdAt");
				createdAt.setAccessible(true);
				createdAt.set(message, equalTimestamp);
			} catch (ReflectiveOperationException exception) {
				throw new RuntimeException(exception);
			}
			chatMessageRepository.saveAndFlush(message);
		}

		List<ChatMessageResponse> first =
			chatService.getHistory(match.getId(), 2, null);
		List<ChatMessageResponse> second =
			chatService.getHistory(match.getId(), 2, first.get(0).id());
		List<ChatMessageResponse> third =
			chatService.getHistory(match.getId(), 2, second.get(0).id());

		assertThat(first).extracting(ChatMessageResponse::text)
			.containsExactly("Message 4", "Message 5");
		assertThat(second).extracting(ChatMessageResponse::text)
			.containsExactly("Message 2", "Message 3");
		assertThat(third).extracting(ChatMessageResponse::text)
			.containsExactly("Message 1");
	}

	@Test
	void unavailableModerationReturns503AndDoesNotPersistOrBroadcast() throws Exception {
		String token = signupAndLogin("chat-moderation-unavailable@example.com");
		Match match = createMatch();
		when(moderationService.isAllowed("No provider")).thenThrow(
			new ModerationUnavailableException("Moderation provider is not configured")
		);

		mockMvc.perform(post("/api/matches/" + match.getId() + "/chat")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"text":"No provider"}
					"""))
			.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.error").exists());

		assertThat(chatMessageRepository.count()).isEqualTo(0);
		verifyNoInteractions(chatBroadcastService);
	}

	private Match createMatch() {
		Match match = new Match();
		match.setTeamA("India");
		match.setTeamB("Australia");
		match.setStatus(MatchStatus.LIVE);
		match.setCurrentInnings(1);
		match.setTotalRuns(0);
		match.setTotalWickets(0);
		match.setLegalBallsBowled(0);
		return matchRepository.saveAndFlush(match);
	}

	private String signupAndLogin(String email) throws Exception {
		mockMvc.perform(post("/api/auth/signup")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"email":"%s","password":"securePassword","name":"Chat Fan"}
					""".formatted(email)))
			.andExpect(status().isCreated());

		MvcResult result = mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"email":"%s","password":"securePassword"}
					""".formatted(email)))
			.andExpect(status().isOk())
			.andReturn();

		Matcher matcher = Pattern.compile("\"token\":\"([^\"]+)\"")
			.matcher(result.getResponse().getContentAsString());
		if (!matcher.find()) {
			throw new IllegalStateException("JWT missing from login response");
		}
		return matcher.group(1);
	}
}
