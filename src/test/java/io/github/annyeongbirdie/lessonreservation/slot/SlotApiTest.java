package io.github.annyeongbirdie.lessonreservation.slot;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;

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
import io.github.annyeongbirdie.lessonreservation.enrollment.Enrollment;
import io.github.annyeongbirdie.lessonreservation.enrollment.EnrollmentRepository;
import io.github.annyeongbirdie.lessonreservation.lesson.LessonType;
import io.github.annyeongbirdie.lessonreservation.student.Student;
import io.github.annyeongbirdie.lessonreservation.student.StudentRepository;

/** GET /api/slots. "지금" = 2026-12-01(화) 10:00 서울. */
@Import({ TestcontainersConfiguration.class, FixedClockConfiguration.class })
@SpringBootTest
@Transactional
class SlotApiTest {

	private static final LocalDateTime CREATED = LocalDateTime.of(2026, 11, 28, 12, 0);

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private StudentRepository studentRepository;

	@Autowired
	private EnrollmentRepository enrollmentRepository;

	private MockMvc mockMvc;
	private Enrollment video45;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
		Student student = studentRepository.save(new Student("테스트 학생", CREATED));
		video45 = enrollmentRepository.save(new Enrollment(student, LessonType.VIDEO_45, 12, CREATED));
	}

	private ResultActions book(String startAt) throws Exception {
		return mockMvc.perform(post("/api/lessons").contentType(MediaType.APPLICATION_JSON)
				.content("{ \"enrollmentId\": %d, \"startAt\": \"%s\" }".formatted(video45.getId(), startAt)));
	}

	private ResultActions slots(String query) throws Exception {
		return mockMvc.perform(get("/api/slots?" + query));
	}

	@Test
	@DisplayName("예약된 수업(buffer 포함)과 차단 시간이 빠지고, 차단 메모는 보이지 않는다")
	void slots_reflectLessonsAndBlocks() throws Exception {
		book("2026-12-03T21:00:00+09:00").andExpect(status().isCreated());
		mockMvc.perform(post("/api/admin/blocked-periods").contentType(MediaType.APPLICATION_JSON).content("""
				{ "startAt": "2026-12-03T09:00:00+09:00", "endAt": "2026-12-03T11:30:00+09:00", "memo": "영화" }
				""")).andExpect(status().isCreated());

		slots("date=2026-12-03&lessonType=VIDEO_45")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.availableStarts[0]").value("2026-12-03T11:30:00+09:00"))
				.andExpect(jsonPath("$.availableStarts", not(hasItem("2026-12-03T21:00:00+09:00"))))
				.andExpect(jsonPath("$.availableStarts", not(hasItem("2026-12-03T21:50:00+09:00"))))
				.andExpect(jsonPath("$.availableStarts", hasItem("2026-12-03T22:00:00+09:00")))
				.andExpect(content().string(not(containsString("영화"))));
	}

	@Test
	@DisplayName("목록에 있는 시각은 실제로 예약된다 (조회와 예약이 같은 규칙)")
	void everyListedSlot_isBookable() throws Exception {
		book("2026-12-03T10:00:00+09:00").andExpect(status().isCreated());
		String body = slots("date=2026-12-03&lessonType=VIDEO_45").andReturn().getResponse().getContentAsString();
		List<String> starts = JsonPath.read(body, "$.availableStarts");

		// 목록의 각 시각에 예약을 시도한다. 하나를 예약하면 주변이 막히니 매번 같은 조건에서 시험하려고 바로 취소한다.
		for (String start : starts) {
			String location = book(start).andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
			mockMvc.perform(patch(location + "/cancel")
					.contentType(MediaType.APPLICATION_JSON).content("{ \"cancelledBy\": \"STUDENT\" }"))
					.andExpect(status().isOk());
		}
	}

	@Test
	@DisplayName("400 INVALID_REQUEST: 없는 수업 종류 / 날짜 빠짐")
	void badParameters() throws Exception {
		slots("date=2026-12-03&lessonType=PIANO")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
		slots("lessonType=VIDEO_45")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
	}

}
