package com.krikbuzz.websocket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

@ExtendWith(MockitoExtension.class)
class MatchWebSocketHandlerTest {

	@Mock
	private WebSocketSession session;

	private MatchWebSocketHandler handler;
	private MatchSessionRegistry sessionRegistry;
	private Map<String, Object> attributes;

	@BeforeEach
	void setUp() {
		sessionRegistry = new MatchSessionRegistry();
		handler = new MatchWebSocketHandler(sessionRegistry);
		attributes = new HashMap<>();
		lenient().when(session.getAttributes()).thenReturn(attributes);
		lenient().when(session.isOpen()).thenReturn(true);
	}

	@Test
	void acceptsValidConnectionAndStoresAttributes() throws Exception {
		when(session.getUri()).thenReturn(URI.create("ws://localhost:8080/ws?matchId=42&since=7"));

		handler.afterConnectionEstablished(session);

		assertEquals(42L, attributes.get("matchId"));
		assertEquals(7, attributes.get("since"));
		assertEquals(7, attributes.get("lastReceivedSequence"));
		verify(session, never()).close(org.mockito.ArgumentMatchers.any(CloseStatus.class));
	}

	@Test
	void defaultsSinceToZeroWhenItIsOmitted() throws Exception {
		when(session.getUri()).thenReturn(URI.create("ws://localhost:8080/ws?matchId=12"));

		handler.afterConnectionEstablished(session);

		assertEquals(12L, attributes.get("matchId"));
		assertEquals(0, attributes.get("since"));
		assertEquals(0, attributes.get("lastReceivedSequence"));
		verify(session, never()).close(org.mockito.ArgumentMatchers.any(CloseStatus.class));
	}

	@Test
	void rejectsMissingMatchId() throws Exception {
		when(session.getUri()).thenReturn(URI.create("ws://localhost:8080/ws?since=3"));

		handler.afterConnectionEstablished(session);

		assertTrue(attributes.isEmpty());
		verify(session).close(CloseStatus.POLICY_VIOLATION);
	}

	@Test
	void rejectsInvalidMatchId() throws Exception {
		when(session.getUri()).thenReturn(URI.create("ws://localhost:8080/ws?matchId=abc&since=3"));

		handler.afterConnectionEstablished(session);

		assertTrue(attributes.isEmpty());
		verify(session).close(CloseStatus.POLICY_VIOLATION);
	}

	@Test
	void rejectsNegativeSince() throws Exception {
		when(session.getUri()).thenReturn(URI.create("ws://localhost:8080/ws?matchId=12&since=-1"));

		handler.afterConnectionEstablished(session);

		assertTrue(attributes.isEmpty());
		verify(session).close(CloseStatus.POLICY_VIOLATION);
	}

	@Test
	void rejectsNonNumericSince() throws Exception {
		when(session.getUri()).thenReturn(URI.create("ws://localhost:8080/ws?matchId=12&since=later"));

		handler.afterConnectionEstablished(session);

		assertTrue(attributes.isEmpty());
		verify(session).close(CloseStatus.POLICY_VIOLATION);
	}

	@Test
	void transportErrorClosesSessionSafely() throws Exception {
		handler.handleTransportError(session, new RuntimeException("transport failure"));

		verify(session).close(CloseStatus.SERVER_ERROR);
	}

	@Test
	void connectionClosureClearsAttributes() {
		attributes.put("matchId", 42L);

		handler.afterConnectionClosed(session, CloseStatus.NORMAL);

		assertTrue(attributes.isEmpty());
	}
}
