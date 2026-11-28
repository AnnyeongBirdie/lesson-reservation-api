package io.github.annyeongbirdie.lessonreservation.lesson;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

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

import io.github.annyeongbirdie.lessonreservation.FixedClockConfiguration;
import io.github.annyeongbirdie.lessonreservation.TestcontainersConfiguration;
import io.github.annyeongbirdie.lessonreservation.enrollment.Enrollment;
import io.github.annyeongbirdie.lessonreservation.enrollment.EnrollmentRepository;
import io.github.annyeongbirdie.lessonreservation.student.Student;
import io.github.annyeongbirdie.lessonreservation.student.StudentRepository;

/**
 * POST /api/lessons, GET /api/lessons/{id} 를 실제 MySQL과 함께 HTTP 요청 모양으로 확인한다.
 * "지금" = 2026-12-01(화) 10:00 서울 (FixedClockConfiguration).
 */
@Import({ TestcontainersConfiguration.class, FixedClockConfiguration.class })
@SpringBootTest
@Transactional
class LessonApiTest {

	private static final LocalDateTime CREATED = LocalDateTime.of(2026, 11, 28, 12, 0);

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private StudentRepository studentRepository;

	@Autowired
	private EnrollmentRepository enrollmentRepository;

	private MockMvc mockMvc;
	private Long video45Id;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
		Student student = studentRepository.save(new Student("테스트 학생", CREATED));
		video45Id = enrollmentRepository.save(new Enrollment(student, LessonType.VIDEO_45, 12, CREATED)).getId();
	}

	private ResultActions book(Long enrollmentId, String startAt) throws Exception {
		String body = """
				{ "enrollmentId": %d, "startAt": "%s" }
				""".formatted(enrollmentId, startAt);
		return mockMvc.perform(post("/api/lessons").contentType(MediaType.APPLICATION_JSON).content(body));
	}

	@Test
	@DisplayName("201: 수 09:00 예약 성공, 끝 09:45, 시각은 +09:00으로 응답")
	void book_success() throws Exception {
		book(video45Id, "2026-12-02T09:00:00+09:00")
				.andExpect(status().isCreated())
				.andExpect(header().exists("Location"))
				.andExpect(jsonPath("$.status").value("BOOKED"))
				.andExpect(jsonPath("$.lessonType").value("VIDEO_45"))
				.andExpect(jsonPath("$.startAt").value("2026-12-02T09:00:00+09:00"))
				.andExpect(jsonPath("$.endAt").value("2026-12-02T09:45:00+09:00"));
	}

	@Test
	@DisplayName("201: 해외(UTC)에서 보낸 00:00Z는 서울 09:00으로 예약")
	void book_fromAbroad_convertedToSeoul() throws Exception {
		book(video45Id, "2026-12-02T00:00:00Z")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.startAt").value("2026-12-02T09:00:00+09:00"));
	}

	@Test
	@DisplayName("400 INVALID_REQUEST: 시간대 없는 시각은 거절")
	void book_withoutOffset_rejected() throws Exception {
		book(video45Id, "2026-12-02T09:00:00")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
	}

	@Test
	@DisplayName("400 INVALID_START_TIME: 09:05")
	void book_notTenMinuteStep() throws Exception {
		book(video45Id, "2026-12-02T09:05:00+09:00")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_START_TIME"));
	}

	@Test
	@DisplayName("400 NOT_A_WEEKDAY: 토요일")
	void book_weekend() throws Exception {
		book(video45Id, "2026-12-05T09:00:00+09:00")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("NOT_A_WEEKDAY"));
	}

	@Test
	@DisplayName("400 OUTSIDE_BOOKING_HOURS: 14:00")
	void book_outsideHours() throws Exception {
		book(video45Id, "2026-12-02T14:00:00+09:00")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("OUTSIDE_BOOKING_HOURS"));
	}

	@Test
	@DisplayName("400 PAST_DEADLINE: 오늘(화) 21:00 수업은 마감(월 18:00)이 지남")
	void book_pastDeadline() throws Exception {
		book(video45Id, "2026-12-01T21:00:00+09:00")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("PAST_DEADLINE"));
	}

	@Test
	@DisplayName("404 ENROLLMENT_NOT_FOUND")
	void book_unknownEnrollment() throws Exception {
		book(999_999L, "2026-12-02T09:00:00+09:00")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("ENROLLMENT_NOT_FOUND"));
	}

	@Test
	@DisplayName("409 LESSON_OVERLAP: 09:00–09:45 뒤 09:50")
	void book_overlap() throws Exception {
		book(video45Id, "2026-12-02T09:00:00+09:00").andExpect(status().isCreated());

		book(video45Id, "2026-12-02T09:50:00+09:00")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("LESSON_OVERLAP"));
	}

	@Test
	@DisplayName("409 NO_LESSONS_LEFT: 1회 등록으로 두 번째 예약")
	void book_noLessonsLeft() throws Exception {
		Student student = studentRepository.save(new Student("1회 학생", CREATED));
		Long oneLessonId = enrollmentRepository.save(new Enrollment(student, LessonType.PHONE_20, 1, CREATED)).getId();
		book(oneLessonId, "2026-12-02T21:00:00+09:00").andExpect(status().isCreated());

		book(oneLessonId, "2026-12-03T21:00:00+09:00")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("NO_LESSONS_LEFT"));
	}

	@Test
	@DisplayName("GET 200: 예약한 수업 조회 / GET 404: 없는 수업")
	void get_lesson() throws Exception {
		String location = book(video45Id, "2026-12-02T09:00:00+09:00")
				.andReturn().getResponse().getHeader("Location");

		mockMvc.perform(get(location))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.startAt").value("2026-12-02T09:00:00+09:00"));
		mockMvc.perform(get("/api/lessons/999999"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("LESSON_NOT_FOUND"));
	}

}
