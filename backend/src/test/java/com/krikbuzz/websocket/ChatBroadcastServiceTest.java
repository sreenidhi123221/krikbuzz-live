package com.krikbuzz.websocket;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import com.krikbuzz.entity.ChatMessage;
import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.User;

import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class ChatBroadcastServiceTest {

	@Mock private WebSocketSession matchingSession;
	@Mock private WebSocketSession otherMatchSession;

	private MatchSessionRegistry registry;
	private ChatBroadcastService broadcastService;
	private Map<String, Object> matchingAttributes;
	private Map<String, Object> otherAttributes;

	@BeforeEach
	void setUp() {
		registry = new MatchSessionRegistry();
		broadcastService = new ChatBroadcastService(registry, new ObjectMapper());
		matchingAttributes = new HashMap<>();
		otherAttributes = new HashMap<>();
		lenient().when(matchingSession.getAttributes()).thenReturn(matchingAttributes);
		lenient().when(otherMatchSession.getAttributes()).thenReturn(otherAttributes);
	}

	@Test
	void broadcastsChatOnlyToRelevantMatchWithTypeField() throws Exception {
		Match match = createMatch(1L);
		User user = new User();
		user.setName("Chat Fan");
		ChatMessage message = new ChatMessage();
		message.setMatch(match);
		message.setUser(user);
		message.setText("Hello fans");

		matchingAttributes.put("matchId", 1L);
		otherAttributes.put("matchId", 2L);
		when(matchingSession.isOpen()).thenReturn(true);
		registry.register(1L, matchingSession);
		registry.register(2L, otherMatchSession);

		broadcastService.broadcast(message);

		verify(matchingSession).sendMessage(org.mockito.ArgumentMatchers.argThat(payload ->
			payload instanceof TextMessage text
				&& text.getPayload().contains("\"type\":\"chat\"")
				&& text.getPayload().contains("\"matchId\":1")
				&& text.getPayload().contains("\"displayName\":\"Chat Fan\"")
				&& text.getPayload().contains("\"text\":\"Hello fans\"")
		));
		verifyNoInteractions(otherMatchSession);
		assertTrue(registry.getSessions(1L).contains(matchingSession));
	}

	private Match createMatch(Long id) {
		Match match = new Match();
		try {
			java.lang.reflect.Field idField = Match.class.getDeclaredField("id");
			idField.setAccessible(true);
			idField.set(match, id);
		} catch (ReflectiveOperationException exception) {
			throw new RuntimeException(exception);
		}
		return match;
	}
}
