package com.krikbuzz;

import com.krikbuzz.config.SecurityConfig;
import com.krikbuzz.controller.HealthController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HealthController.class)
@Import(SecurityConfig.class)
class HealthControllerTest {

	@Autowired
	private MockMvc mockMvc;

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
			.andExpect(status().isForbidden());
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
