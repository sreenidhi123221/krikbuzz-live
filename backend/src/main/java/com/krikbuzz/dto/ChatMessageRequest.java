package com.krikbuzz.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatMessageRequest(
	@NotBlank(message = "Message text is required")
	@Size(max = 1000, message = "Message text must not exceed 1000 characters")
	String text
) {
}
