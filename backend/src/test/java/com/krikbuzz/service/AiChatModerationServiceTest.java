package com.krikbuzz.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class AiChatModerationServiceTest {

	@Mock private ModerationHttpTransport transport;

	@Test
	void missingProviderFailsClosed() {
		AiChatModerationService service = service("", "", "");

		assertThatThrownBy(() -> service.isAllowed("Hello"))
			.isInstanceOf(AiChatModerationService.ModerationUnavailableException.class);
	}

	@Test
	void missingCredentialsFailClosed() {
		AiChatModerationService service = service("openai", "", "");

		assertThatThrownBy(() -> service.isAllowed("Hello"))
			.isInstanceOf(AiChatModerationService.ModerationUnavailableException.class);
	}

	@Test
	void unsupportedProviderFailsClosed() {
		AiChatModerationService service = service("other", "https://example.test/moderations", "test-key");

		assertThatThrownBy(() -> service.isAllowed("Hello"))
			.isInstanceOf(AiChatModerationService.ModerationUnavailableException.class);
	}

	@Test
	void nonSuccessfulAndInvalidResponsesFailClosed() throws Exception {
		AiChatModerationService service = service(
			"openai",
			"https://example.test/moderations",
			"test-key"
		);
		when(transport.post(any(), any(), any(), any(Duration.class)))
			.thenReturn(new ModerationHttpResponse(500, ""))
			.thenReturn(new ModerationHttpResponse(200, "{\"results\":[]}"));

		assertThatThrownBy(() -> service.isAllowed("Hello"))
			.isInstanceOf(AiChatModerationService.ModerationUnavailableException.class);
		assertThatThrownBy(() -> service.isAllowed("Hello"))
			.isInstanceOf(AiChatModerationService.ModerationUnavailableException.class);
	}

	@Test
	void flaggedAndAllowedResponsesAreDeterministic() throws Exception {
		AiChatModerationService service = service(
			"openai",
			"https://example.test/moderations",
			"test-key"
		);
		when(transport.post(any(), any(), any(), any(Duration.class)))
			.thenReturn(new ModerationHttpResponse(200, "{\"results\":[{\"flagged\":true}]}"))
			.thenReturn(new ModerationHttpResponse(200, "{\"results\":[{\"flagged\":false}]}"));

		org.junit.jupiter.api.Assertions.assertFalse(service.isAllowed("Blocked"));
		org.junit.jupiter.api.Assertions.assertTrue(service.isAllowed("Allowed"));
	}

	@Test
	void transportTimeoutFailsClosed() throws Exception {
		AiChatModerationService service = service(
			"openai",
			"https://example.test/moderations",
			"test-key"
		);
		when(transport.post(any(), any(), any(), any(Duration.class)))
			.thenThrow(new java.net.SocketTimeoutException("timeout"));

		assertThatThrownBy(() -> service.isAllowed("Hello"))
			.isInstanceOf(AiChatModerationService.ModerationUnavailableException.class);
	}

	private AiChatModerationService service(String provider, String endpoint, String apiKey) {
		return new AiChatModerationService(
			new ObjectMapper(),
			provider,
			endpoint,
			apiKey,
			"",
			3000,
			transport
		);
	}
}
