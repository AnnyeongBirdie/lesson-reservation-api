package io.github.annyeongbirdie.lessonreservation.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import io.github.annyeongbirdie.lessonreservation.TestcontainersConfiguration;

/**
 * 우리 컨트롤러까지 오지 못한 요청(없는 주소, 지원하지 않는 메서드)도
 * 다른 오류와 같은 { "code", "message" } 형식으로 응답하는지 확인한다.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class ErrorFormatApiTest {

	@Autowired
	private WebApplicationContext context;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
	}

	@Test
	@DisplayName("404: 없는 주소도 {code, message} 형식")
	void unknownPath_returnsNotFoundInOurFormat() throws Exception {
		mockMvc.perform(get("/api/nope"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"))
				.andExpect(jsonPath("$.message").isNotEmpty());
	}

	@Test
	@DisplayName("405: GET만 받는 주소에 POST → {code, message} 형식, Allow: GET 헤더 유지")
	void wrongMethod_returnsMethodNotAllowedInOurFormat() throws Exception {
		mockMvc.perform(post("/api/slots"))
				.andExpect(status().isMethodNotAllowed())
				.andExpect(header().string("Allow", "GET"))
				.andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"))
				.andExpect(jsonPath("$.message").isNotEmpty());
	}

}
