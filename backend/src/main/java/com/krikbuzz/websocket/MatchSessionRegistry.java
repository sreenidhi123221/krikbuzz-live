package com.krikbuzz.websocket;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

import org.springframework.web.socket.WebSocketSession;
import org.springframework.stereotype.Component;

@Component
public class MatchSessionRegistry {

	private final ConcurrentHashMap<Long, CopyOnWriteArraySet<WebSocketSession>> sessions =
		new ConcurrentHashMap<>();
	private final ConcurrentHashMap<Long, Object> matchLocks = new ConcurrentHashMap<>();

	public void register(Long matchId, WebSocketSession session) {
		sessions.computeIfAbsent(matchId, ignored -> new CopyOnWriteArraySet<>()).add(session);
	}

	public void unregister(WebSocketSession session) {
		Object matchIdValue = session.getAttributes().get("matchId");
		if (matchIdValue instanceof Long matchId) {
			sessions.computeIfPresent(matchId, (ignored, matchSessions) -> {
				matchSessions.remove(session);
				return matchSessions.isEmpty() ? null : matchSessions;
			});
		}
	}

	public Set<WebSocketSession> getSessions(Long matchId) {
		CopyOnWriteArraySet<WebSocketSession> matchSessions = sessions.get(matchId);
		return matchSessions == null
			? Set.of()
			: Set.copyOf(matchSessions);
	}

	public Object lockForMatch(Long matchId) {
		return matchLocks.computeIfAbsent(matchId, ignored -> new Object());
	}

	public void remove(WebSocketSession session) {
		unregister(session);
	}
}
