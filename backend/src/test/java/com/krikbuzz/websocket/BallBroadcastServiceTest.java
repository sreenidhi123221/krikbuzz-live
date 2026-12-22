package com.krikbuzz.websocket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.Match;

import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class BallBroadcastServiceTest {

	@Mock
	private WebSocketSession matchingSession;

	@Mock
	private WebSocketSession otherMatchSession;

	@Mock
	private WebSocketSession failingSession;

	private MatchSessionRegistry registry;
	private BallBroadcastService broadcastService;
	private Map<String, Object> matchingAttributes;
	private Map<String, Object> otherAttributes;
	private Map<String, Object> failingAttributes;

	@BeforeEach
	void setUp() {
		registry = new MatchSessionRegistry();
		broadcastService = new BallBroadcastService(registry, new ObjectMapper());
		matchingAttributes = new HashMap<>();
		otherAttributes = new HashMap<>();
		failingAttributes = new HashMap<>();
		lenient().when(matchingSession.getAttributes()).thenReturn(matchingAttributes);
		lenient().when(otherMatchSession.getAttributes()).thenReturn(otherAttributes);
		lenient().when(failingSession.getAttributes()).thenReturn(failingAttributes);
	}

	@Test
	void broadcastsSavedBallOnlyToMatchingClientAndUpdatesSequence() throws Exception {
		Match match = createMatch(1L);
		Ball ball = createBall(match, 5);
		matchingAttributes.put("matchId", 1L);
		matchingAttributes.put("lastReceivedSequence", 2);
		otherAttributes.put("matchId", 2L);
		when(matchingSession.isOpen()).thenReturn(true);
		registry.register(1L, matchingSession);
		registry.register(2L, otherMatchSession);

		broadcastService.broadcast(ball);

		verify(matchingSession).sendMessage(org.mockito.ArgumentMatchers.argThat(message ->
			message instanceof TextMessage text
				&& text.getPayload().contains("\"type\":\"ball\"")
				&& text.getPayload().contains("\"seq\":5")
				&& text.getPayload().contains("\"matchId\":1")
				&& text.getPayload().contains("\"sequenceNumber\":5")
				&& text.getPayload().contains("\"totalRuns\":5")
				&& text.getPayload().contains("\"wicket\":false")
		));
		assertEquals(5, matchingAttributes.get("lastReceivedSequence"));
		org.mockito.Mockito.verifyNoInteractions(otherMatchSession);
		assertTrue(registry.getSessions(1L).contains(matchingSession));
	}

	@Test
	void sendFailureDoesNotPreventOtherClientsReceivingBall() throws Exception {
		Match match = createMatch(1L);
		Ball ball = createBall(match, 3);
		matchingAttributes.put("matchId", 1L);
		matchingAttributes.put("lastReceivedSequence", 0);
		failingAttributes.put("matchId", 1L);
		failingAttributes.put("lastReceivedSequence", 0);
		when(matchingSession.isOpen()).thenReturn(true);
		when(failingSession.isOpen()).thenReturn(true);
		doThrow(new RuntimeException("send failed")).when(failingSession)
			.sendMessage(org.mockito.ArgumentMatchers.any(TextMessage.class));
		registry.register(1L, failingSession);
		registry.register(1L, matchingSession);

		broadcastService.broadcast(ball);

		verify(matchingSession).sendMessage(org.mockito.ArgumentMatchers.any(TextMessage.class));
		verify(failingSession).sendMessage(org.mockito.ArgumentMatchers.any(TextMessage.class));
		assertEquals(3, matchingAttributes.get("lastReceivedSequence"));
		assertTrue(!registry.getSessions(1L).contains(failingSession));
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

	private Ball createBall(Match match, int sequenceNumber) {
		Ball ball = new Ball();
		ball.setMatch(match);
		ball.setSequenceNumber(sequenceNumber);
		ball.setInnings(1);
		ball.setOverNumber(0);
		ball.setBallNumber(sequenceNumber);
		ball.setBatsmanRuns(4);
		ball.setExtraRuns(1);
		ball.setTotalRuns(5);
		ball.setWicket(false);
		return ball;
	}
}
