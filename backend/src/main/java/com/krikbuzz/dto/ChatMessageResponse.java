package com.krikbuzz.dto;

import java.time.LocalDateTime;

import com.krikbuzz.entity.ChatMessage;

public record ChatMessageResponse(
	Long id,
	Long matchId,
	String displayName,
	String text,
	LocalDateTime timestamp
) {
	public static ChatMessageResponse fromEntity(ChatMessage message) {
		return new ChatMessageResponse(
			message.getId(),
			message.getMatch().getId(),
			message.getUser().getName(),
			message.getText(),
			message.getCreatedAt()
		);
	}
}
