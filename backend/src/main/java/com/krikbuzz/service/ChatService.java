package com.krikbuzz.service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.krikbuzz.dto.ChatMessageRequest;
import com.krikbuzz.dto.ChatMessageResponse;
import com.krikbuzz.entity.ChatMessage;
import com.krikbuzz.entity.Match;
import com.krikbuzz.entity.User;
import com.krikbuzz.repository.ChatMessageRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.repository.UserRepository;
import com.krikbuzz.websocket.ChatBroadcastService;

import jakarta.persistence.EntityNotFoundException;

@Service
public class ChatService {

	public static final int MAX_MESSAGE_LENGTH = 1000;
	public static final int MAX_MESSAGES_PER_WINDOW = 5;
	public static final long RATE_WINDOW_SECONDS = 10;
	public static final int DEFAULT_HISTORY_LIMIT = 50;
	public static final int MAX_HISTORY_LIMIT = 100;

	private final MatchRepository matchRepository;
	private final UserRepository userRepository;
	private final ChatMessageRepository chatMessageRepository;
	private final ChatModerationService moderationService;
	private final ChatBroadcastService chatBroadcastService;
	private final Map<Long, ArrayDeque<RateReservation>> rateWindows = new ConcurrentHashMap<>();

	public ChatService(
		MatchRepository matchRepository,
		UserRepository userRepository,
		ChatMessageRepository chatMessageRepository,
		ChatModerationService moderationService,
		ChatBroadcastService chatBroadcastService
	) {
		this.matchRepository = matchRepository;
		this.userRepository = userRepository;
		this.chatMessageRepository = chatMessageRepository;
		this.moderationService = moderationService;
		this.chatBroadcastService = chatBroadcastService;
	}

	@Transactional
	public ChatMessageResponse sendMessage(Long matchId, ChatMessageRequest request) {
		User user = authenticatedUser();
		Match match = matchRepository.findById(matchId)
			.orElseThrow(() -> new EntityNotFoundException("Match not found"));

		String text = request == null || request.text() == null
			? ""
			: request.text().trim();
		if (text.isEmpty()) {
			throw new InvalidChatMessageException("Message text is required");
		}
		if (text.length() > MAX_MESSAGE_LENGTH) {
			throw new InvalidChatMessageException("Message text must not exceed 1000 characters");
		}

		if (!moderationService.isAllowed(text)) {
			throw new ChatRejectedException("Message was rejected by moderation");
		}

		RateReservation reservation = tryConsumeRateLimit(user.getId());
		if (reservation == null) {
			throw new ChatRateLimitException("Maximum of 5 messages per 10 seconds exceeded");
		}

		ChatMessage message = new ChatMessage();
		message.setMatch(match);
		message.setUser(user);
		message.setText(text);
		try {
			message = chatMessageRepository.saveAndFlush(message);
		} catch (RuntimeException exception) {
			releaseRateLimit(user.getId(), reservation);
			throw exception;
		}

		ChatMessageResponse response = ChatMessageResponse.fromEntity(message);
		registerTransactionSynchronization(user.getId(), reservation, response);
		return response;
	}

	private void registerTransactionSynchronization(
		Long userId,
		RateReservation reservation,
		ChatMessageResponse response
	) {
		if (!TransactionSynchronizationManager.isSynchronizationActive()) {
			return;
		}
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				chatBroadcastService.broadcast(response);
			}

			@Override
			public void afterCompletion(int status) {
				if (status != TransactionSynchronization.STATUS_COMMITTED) {
					releaseRateLimit(userId, reservation);
				}
			}
		});
	}

	@Transactional(readOnly = true)
	public List<ChatMessageResponse> getHistory(Long matchId, Integer limit, Long beforeId) {
		Match match = matchRepository.findById(matchId)
			.orElseThrow(() -> new EntityNotFoundException("Match not found"));
		int boundedLimit = limit == null ? DEFAULT_HISTORY_LIMIT : Math.max(1, Math.min(limit, MAX_HISTORY_LIMIT));

		List<ChatMessage> messages;
		PageRequest page = PageRequest.of(0, boundedLimit);
		if (beforeId == null) {
			messages = chatMessageRepository.findByMatchOrderByIdDesc(match, page);
		} else {
			messages = chatMessageRepository.findByMatchAndIdLessThanOrderByIdDesc(
				match,
				beforeId,
				page
			);
		}
		Collections.reverse(messages);

		List<ChatMessageResponse> response = new ArrayList<>(messages.size());
		for (ChatMessage message : messages) {
			response.add(ChatMessageResponse.fromEntity(message));
		}
		return response;
	}

	private User authenticatedUser() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated()
			|| "anonymousUser".equals(authentication.getPrincipal())) {
			throw new AuthenticationRequiredException("Authentication is required");
		}
		return userRepository.findByEmail(authentication.getName())
			.orElseThrow(() -> new EntityNotFoundException("Authenticated user not found"));
	}

	private RateReservation tryConsumeRateLimit(Long userId) {
		if (userId == null) {
			throw new IllegalStateException("Authenticated user has no persisted ID");
		}
		ArrayDeque<RateReservation> timestamps =
			rateWindows.computeIfAbsent(userId, ignored -> new ArrayDeque<>());
		synchronized (timestamps) {
			Instant cutoff = Instant.now().minusSeconds(RATE_WINDOW_SECONDS);
			while (!timestamps.isEmpty() && timestamps.peek().isBefore(cutoff)) {
				timestamps.removeFirst();
			}
			if (timestamps.size() >= MAX_MESSAGES_PER_WINDOW) {
				return null;
			}
			RateReservation reservation = new RateReservation(Instant.now());
			timestamps.addLast(reservation);
			return reservation;
		}
	}

	private void releaseRateLimit(Long userId, RateReservation reservation) {
		ArrayDeque<RateReservation> timestamps = rateWindows.get(userId);
		if (timestamps == null) {
			return;
		}
		synchronized (timestamps) {
			timestamps.remove(reservation);
		}
	}

	private static class RateReservation {
		private final Instant reservedAt;

		private RateReservation(Instant reservedAt) {
			this.reservedAt = reservedAt;
		}

		public boolean isBefore(Instant cutoff) {
			return reservedAt.isBefore(cutoff);
		}
	}

	public static class InvalidChatMessageException extends RuntimeException {
		public InvalidChatMessageException(String message) { super(message); }
	}
	public static class ChatRejectedException extends RuntimeException {
		public ChatRejectedException(String message) { super(message); }
	}
	public static class ChatRateLimitException extends RuntimeException {
		public ChatRateLimitException(String message) { super(message); }
	}
	public static class AuthenticationRequiredException extends RuntimeException {
		public AuthenticationRequiredException(String message) { super(message); }
	}
}
