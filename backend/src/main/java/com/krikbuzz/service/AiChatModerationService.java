package com.krikbuzz.service;

import java.net.URI;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class AiChatModerationService implements ChatModerationService {

	private final ObjectMapper objectMapper;
	private final String provider;
	private final String endpoint;
	private final String apiKey;
	private final String model;
	private final Duration timeout;
	private final ModerationHttpTransport httpTransport;

	public AiChatModerationService(
		ObjectMapper objectMapper,
		@Value("${chat.moderation.provider:}") String provider,
		@Value("${chat.moderation.endpoint:https://api.openai.com/v1/moderations}") String endpoint,
		@Value("${chat.moderation.api-key:}") String apiKey,
		@Value("${chat.moderation.model:}") String model,
		@Value("${chat.moderation.timeout-ms:3000}") long timeoutMs,
		ModerationHttpTransport httpTransport
	) {
		this.objectMapper = objectMapper;
		this.provider = provider == null ? "" : provider.trim();
		this.endpoint = endpoint;
		this.apiKey = apiKey == null ? "" : apiKey.trim();
		this.model = model == null ? "" : model.trim();
		this.timeout = Duration.ofMillis(Math.max(timeoutMs, 100));
		this.httpTransport = httpTransport;
	}

	@Override
	public boolean isAllowed(String text) {
		if (provider.isBlank()) {
			throw new ModerationUnavailableException("Moderation provider is not configured");
		}
		if (!"openai".equalsIgnoreCase(provider) && !"openai-compatible".equalsIgnoreCase(provider)) {
			throw new ModerationUnavailableException("Configured moderation provider is unsupported");
		}
		if (apiKey.isBlank()) {
			throw new ModerationUnavailableException("Moderation provider credentials are not configured");
		}

		try {
			Map<String, Object> requestBody = new LinkedHashMap<>();
			requestBody.put("input", text);
			if (!model.isBlank()) {
				requestBody.put("model", model);
			}

			URI endpointUri = URI.create(endpoint);
			String responseBody;
			int statusCode;
			try {
				ModerationHttpResponse response = httpTransport.post(
					endpointUri,
					apiKey,
					objectMapper.writeValueAsString(requestBody),
					timeout
				);
				statusCode = response.statusCode();
				responseBody = response.body();
			} catch (Exception exception) {
				throw new ModerationUnavailableException("Moderation provider is unavailable");
			}
			if (statusCode < 200 || statusCode >= 300) {
				throw new ModerationUnavailableException("Moderation provider is unavailable");
			}

			JsonNode root = objectMapper.readTree(responseBody);
			JsonNode results = root.path("results");
			if (!results.isArray() || results.isEmpty()) {
				throw new ModerationUnavailableException("Moderation provider returned an invalid response");
			}
			JsonNode flagged = results.get(0).get("flagged");
			if (flagged == null || !flagged.isBoolean()) {
				throw new ModerationUnavailableException("Moderation provider returned an invalid response");
			}
			return !flagged.booleanValue();
		} catch (ModerationUnavailableException exception) {
			throw exception;
		} catch (Exception exception) {
			throw new ModerationUnavailableException("Moderation provider is unavailable");
		}
	}

	public static class ModerationUnavailableException extends RuntimeException {
		public ModerationUnavailableException(String message) { super(message); }
	}
}
