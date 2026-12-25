package com.krikbuzz.service;

import java.net.URI;
import java.time.Duration;

public interface ModerationHttpTransport {
	ModerationHttpResponse post(URI endpoint, String apiKey, String body, Duration timeout)
		throws Exception;
}
