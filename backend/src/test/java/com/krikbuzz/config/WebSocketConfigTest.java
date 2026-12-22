package com.krikbuzz.config;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import com.krikbuzz.websocket.MatchSessionRegistry;
import com.krikbuzz.websocket.MatchWebSocketHandler;

class WebSocketConfigTest {

	@Test
	void websocketConfigurationLoadsWithoutCircularDependency() {
		try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
			context.register(
				WebSocketConfig.class,
				MatchSessionRegistry.class,
				MatchWebSocketHandler.class
			);
			context.refresh();

			MatchSessionRegistry registry = context.getBean(MatchSessionRegistry.class);
			MatchWebSocketHandler handler = context.getBean(MatchWebSocketHandler.class);
			WebSocketConfig config = context.getBean(WebSocketConfig.class);

			assertNotNull(registry);
			assertNotNull(handler);
			assertNotNull(config);
			assertSame(handler, context.getBean(MatchWebSocketHandler.class));
		}
	}

	@Test
	void websocketEndpointIsRegisteredAtWs() {
		WebSocketHandlerRegistry registry =
			org.mockito.Mockito.mock(WebSocketHandlerRegistry.class);

		MatchSessionRegistry sessionRegistry = new MatchSessionRegistry();
		MatchWebSocketHandler handler = new MatchWebSocketHandler(sessionRegistry);
		WebSocketConfig config = new WebSocketConfig(handler);
		org.springframework.web.socket.config.annotation.WebSocketHandlerRegistration registration =
			org.mockito.Mockito.mock(
				org.springframework.web.socket.config.annotation.WebSocketHandlerRegistration.class
			);

		org.mockito.Mockito.when(registry.addHandler(handler, "/ws")).thenReturn(registration);

		config.registerWebSocketHandlers(registry);

		verify(registry).addHandler(handler, "/ws");
		verify(registration).setAllowedOrigins("http://localhost:5173");
	}
}
