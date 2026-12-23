package com.krikbuzz;

import com.krikbuzz.config.SecurityConfig;
import com.krikbuzz.controller.HealthController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import com.krikbuzz.security.JwtAuthenticationFilter;
import com.krikbuzz.repository.UserRepository;
import com.krikbuzz.service.JwtService;
import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HealthController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class HealthControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private JwtService jwtService;

	@MockitoBean
	private UserRepository userRepository;

	@Test
	void malformedBearerTokenLeavesProtectedEndpointUnauthorized() throws Exception {
		when(jwtService.getEmail("not-a-valid-token"))
			.thenThrow(new io.jsonwebtoken.security.SignatureException("Invalid signature"));

		mockMvc.perform(get("/api/other")
				.header("Authorization", "Bearer not-a-valid-token"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void healthEndpointIsPublic() throws Exception {
		mockMvc.perform(get("/api/health"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("ok"));
	}

	@Test
	void otherRequestsRemainProtected() throws Exception {
		mockMvc.perform(get("/api/other"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void nonGetHealthRequestRemainsProtected() throws Exception {
		mockMvc.perform(post("/api/health"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void websocketHandshakeEndpointIsPublic() throws Exception {
		mockMvc.perform(get("/ws"))
			.andExpect(status().isNotFound());
	}

	@Test
	void websocketSubpathsRequireAuthentication() throws Exception {
		mockMvc.perform(get("/ws/unrelated"))
			.andExpect(status().isUnauthorized());
	}
}
