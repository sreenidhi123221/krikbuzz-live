package com.krikbuzz.websocket;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.stereotype.Component;

@Component
public class MatchWebSocketHandler extends TextWebSocketHandler {

	private static final String MATCH_ID_ATTRIBUTE = "matchId";
	private static final String SINCE_ATTRIBUTE = "since";
	private static final String LAST_SEQUENCE_ATTRIBUTE = "lastReceivedSequence";
	private final MatchSessionRegistry sessionRegistry;

	public MatchWebSocketHandler(MatchSessionRegistry sessionRegistry) {
		this.sessionRegistry = sessionRegistry;
	}

	@Override
	public void afterConnectionEstablished(WebSocketSession session) throws Exception {
		try {
			Map<String, String> parameters = readQueryParameters(session);
			String matchId = parameters.get(MATCH_ID_ATTRIBUTE);
			String sinceValue = parameters.get(SINCE_ATTRIBUTE);

			if (matchId == null || matchId.isBlank()) {
				closeSession(session, CloseStatus.POLICY_VIOLATION);
				return;
			}

			long parsedMatchId;
			try {
				parsedMatchId = Long.parseLong(matchId);
			} catch (NumberFormatException exception) {
				closeSession(session, CloseStatus.POLICY_VIOLATION);
				return;
			}

			if (parsedMatchId <= 0) {
				closeSession(session, CloseStatus.POLICY_VIOLATION);
				return;
			}

			int since = 0;
			if (sinceValue != null && !sinceValue.isBlank()) {
				try {
					since = Integer.parseInt(sinceValue);
				} catch (NumberFormatException exception) {
					closeSession(session, CloseStatus.POLICY_VIOLATION);
					return;
				}

				if (since < 0) {
					closeSession(session, CloseStatus.POLICY_VIOLATION);
					return;
				}
			}

			session.getAttributes().put(MATCH_ID_ATTRIBUTE, parsedMatchId);
			session.getAttributes().put(SINCE_ATTRIBUTE, since);
			session.getAttributes().put(LAST_SEQUENCE_ATTRIBUTE, since);
			sessionRegistry.register(parsedMatchId, session);
		} catch (Exception exception) {
			closeSession(session, CloseStatus.SERVER_ERROR);
		}
	}

	@Override
	public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
		sessionRegistry.unregister(session);
		closeSession(session, CloseStatus.SERVER_ERROR);
	}

	@Override
	public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
		sessionRegistry.unregister(session);
		session.getAttributes().clear();
	}

	@Override
	protected void handleTextMessage(WebSocketSession session, TextMessage message) {
		// Ball broadcasting is intentionally not implemented in this foundation task.
	}

	private Map<String, String> readQueryParameters(WebSocketSession session) {
		Map<String, String> parameters = new HashMap<>();
		if (session.getUri() == null || session.getUri().getRawQuery() == null) {
			return parameters;
		}

		for (String parameter : session.getUri().getRawQuery().split("&")) {
			String[] parts = parameter.split("=", 2);
			if (parts.length == 2) {
				String name = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
				String value = URLDecoder.decode(parts[1], StandardCharsets.UTF_8);
				parameters.put(name, value);
			}
		}

		return parameters;
	}

	private void closeSession(WebSocketSession session, CloseStatus status) {
		try {
			if (session.isOpen()) {
				session.close(status);
			}
		} catch (Exception exception) {
			// The session transport is already unavailable.
		}
	}
}
