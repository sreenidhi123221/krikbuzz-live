package com.krikbuzz.websocket;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import com.krikbuzz.dto.BallResponse;
import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.Match;

import tools.jackson.databind.ObjectMapper;

@Service
public class BallBroadcastService {

	private final MatchSessionRegistry sessionRegistry;
	private final ObjectMapper objectMapper;

	public BallBroadcastService(MatchSessionRegistry sessionRegistry, ObjectMapper objectMapper) {
		this.sessionRegistry = sessionRegistry;
		this.objectMapper = objectMapper;
	}

	public void broadcast(Ball ball) {
		if (ball == null || ball.getMatch() == null) {
			return;
		}

		Match match = ball.getMatch();
		if (match.getId() == null) {
			return;
		}

		synchronized (sessionRegistry.lockForMatch(match.getId())) {
			for (WebSocketSession session : sessionRegistry.getSessions(match.getId())) {
				if (!session.isOpen()) {
					sessionRegistry.remove(session);
					continue;
				}

				Object subscribedMatchId = session.getAttributes().get("matchId");
				if (!match.getId().equals(subscribedMatchId)) {
					continue;
				}

				try {
					Map<String, Object> payload = new LinkedHashMap<>();
					payload.put("type", "ball");
					payload.put("seq", ball.getSequenceNumber());
					payload.put("matchId", match.getId());
					payload.put("ball", BallResponse.fromEntity(ball));

					session.sendMessage(new TextMessage(objectMapper.writeValueAsString(payload)));
					updateLastReceivedSequence(session, ball.getSequenceNumber());
				} catch (Exception exception) {
					sessionRegistry.remove(session);
					closeSafely(session);
				}
			}
		}
	}

	private void updateLastReceivedSequence(WebSocketSession session, int sequenceNumber) {
		Object currentValue = session.getAttributes().get("lastReceivedSequence");
		int currentSequence = currentValue instanceof Integer value ? value : -1;
		if (sequenceNumber > currentSequence) {
			session.getAttributes().put("lastReceivedSequence", sequenceNumber);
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
