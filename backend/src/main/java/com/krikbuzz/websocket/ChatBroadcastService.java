package com.krikbuzz.websocket;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import com.krikbuzz.dto.ChatMessageResponse;
import com.krikbuzz.entity.ChatMessage;

import tools.jackson.databind.ObjectMapper;

@Service
public class ChatBroadcastService {

	private final MatchSessionRegistry sessionRegistry;
	private final ObjectMapper objectMapper;

	public ChatBroadcastService(MatchSessionRegistry sessionRegistry, ObjectMapper objectMapper) {
		this.sessionRegistry = sessionRegistry;
		this.objectMapper = objectMapper;
	}

	public void broadcast(ChatMessage message) {
		if (message == null || message.getMatch() == null || message.getMatch().getId() == null) {
			return;
		}
		broadcast(ChatMessageResponse.fromEntity(message));
	}

	public void broadcast(ChatMessageResponse message) {
		if (message == null || message.matchId() == null) {
			return;
		}

		Long matchId = message.matchId();
		synchronized (sessionRegistry.lockForMatch(matchId)) {
			for (WebSocketSession session : sessionRegistry.getSessions(matchId)) {
				if (!session.isOpen()) {
					sessionRegistry.remove(session);
					continue;
				}
				if (!matchId.equals(session.getAttributes().get("matchId"))) {
					continue;
				}

				try {
					Map<String, Object> payload = new LinkedHashMap<>();
					payload.put("type", "chat");
					payload.put("matchId", matchId);
					payload.put("message", message);
					session.sendMessage(new TextMessage(objectMapper.writeValueAsString(payload)));
				} catch (Exception exception) {
					sessionRegistry.remove(session);
					closeSafely(session);
				}
			}
		}
	}

	private void closeSafely(WebSocketSession session) {
		try {
			if (session.isOpen()) {
				session.close(CloseStatus.SERVER_ERROR);
			}
		} catch (Exception exception) {
			// The session transport is already unavailable.
		}
	}
}
