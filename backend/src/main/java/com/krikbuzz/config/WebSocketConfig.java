package com.krikbuzz.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import com.krikbuzz.websocket.MatchWebSocketHandler;
import com.krikbuzz.websocket.MatchSessionRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

	private final MatchWebSocketHandler matchWebSocketHandler;

	public WebSocketConfig(MatchWebSocketHandler matchWebSocketHandler) {
		this.matchWebSocketHandler = matchWebSocketHandler;
	}

	@Bean
	public MatchSessionRegistry matchSessionRegistry() {
		return new MatchSessionRegistry();
	}

	@Bean
	public MatchWebSocketHandler matchWebSocketHandler(MatchSessionRegistry matchSessionRegistry) {
		return new MatchWebSocketHandler(matchSessionRegistry);
	}

	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		registry.addHandler(matchWebSocketHandler, "/ws")
			.setAllowedOrigins("http://localhost:5173");
	}
}
