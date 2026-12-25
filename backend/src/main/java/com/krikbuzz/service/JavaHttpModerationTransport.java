package com.krikbuzz.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.springframework.stereotype.Component;

@Component
public class JavaHttpModerationTransport implements ModerationHttpTransport {
	@Override
	public ModerationHttpResponse post(
		URI endpoint,
		String apiKey,
		String body,
		Duration timeout
	) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(endpoint)
			.timeout(timeout)
			.header("Authorization", "Bearer " + apiKey)
			.header("Content-Type", "application/json")
			.POST(HttpRequest.BodyPublishers.ofString(body))
			.build();
		HttpResponse<String> response = HttpClient.newBuilder()
			.connectTimeout(timeout)
			.build()
			.send(request, HttpResponse.BodyHandlers.ofString());
		return new ModerationHttpResponse(response.statusCode(), response.body());
	}
}
