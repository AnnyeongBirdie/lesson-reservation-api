package io.github.annyeongbirdie.lessonreservation.admin;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.jayway.jsonpath.JsonPath;

import io.github.annyeongbirdie.lessonreservation.FixedClockConfiguration;
import io.github.annyeongbirdie.lessonreservation.TestcontainersConfiguration;

/** 학생 → 수강 등록 → 예약까지 API만으로 이어지는지 확인한다. */
@Import({ TestcontainersConfiguration.class, FixedClockConfiguration.class })
@SpringBootTest
@Transactional
class AdminApiTest {

	@Autowired
	private WebApplicationContext context;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
	}

	private ResultActions postJson(String url, String body) throws Exception {
		return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private Long idOf(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	@Test
	@DisplayName("201: 학생 → 수강 등록 → 예약이 API만으로 이어진다")
	void student_enrollment_lesson_flow() throws Exception {
		Long studentId = idOf(postJson("/api/admin/students", "{ \"displayName\": \"학생 A\" }")
				.andExpect(status().isCreated()));
		Long enrollmentId = idOf(postJson("/api/admin/enrollments",
				"{ \"studentId\": %d, \"lessonType\": \"PHONE_30\", \"totalLessons\": 8 }".formatted(studentId))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.lessonType").value("PHONE_30")));

		postJson("/api/lessons", "{ \"enrollmentId\": %d, \"startAt\": \"2026-12-02T21:00:00+09:00\" }".formatted(enrollmentId))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.endAt").value("2026-12-02T21:30:00+09:00"));
	}

	@Test
	@DisplayName("400: 이름이 비어 있는 학생")
	void student_blankName() throws Exception {
		postJson("/api/admin/students", "{ \"displayName\": \" \" }")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
	}

	@Test
	@DisplayName("404 STUDENT_NOT_FOUND: 없는 학생으로 등록")
	void enrollment_unknownStudent() throws Exception {
		postJson("/api/admin/enrollments", "{ \"studentId\": 999999, \"lessonType\": \"PHONE_20\", \"totalLessons\": 12 }")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("STUDENT_NOT_FOUND"));
	}

	@Test
	@DisplayName("400: 총 회차가 0")
	void enrollment_zeroLessons() throws Exception {
		Long studentId = idOf(postJson("/api/admin/students", "{ \"displayName\": \"학생 B\" }"));

		postJson("/api/admin/enrollments", "{ \"studentId\": %d, \"lessonType\": \"PHONE_20\", \"totalLessons\": 0 }".formatted(studentId))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
	}

}
