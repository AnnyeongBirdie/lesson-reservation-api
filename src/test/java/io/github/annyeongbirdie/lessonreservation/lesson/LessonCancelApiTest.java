package io.github.annyeongbirdie.lessonreservation.lesson;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
 * PATCH /api/lessons/{id}/cancel, GET /api/admin/lessons/{id}/history.
 * "지금" = 2026-12-01(화) 10:00 서울. 마감이 이미 지난 수업은 API로 예약할 수 없어서 저장소로 직접 넣는다.
 */
@Import({ TestcontainersConfiguration.class, FixedClockConfiguration.class })
@SpringBootTest
@Transactional
class LessonCancelApiTest {

	private static final LocalDateTime CREATED = LocalDateTime.of(2026, 11, 28, 12, 0);
	private static final LocalDateTime TONIGHT_21 = LocalDateTime.of(2026, 12, 1, 21, 0); // 마감(11/30 18:00) 지남
	private static final LocalDateTime TODAY_09 = LocalDateTime.of(2026, 12, 1, 9, 0); // 이미 시작함

	@Autowired
	private WebApplicationContext context;

	@Autowired
	private StudentRepository studentRepository;

	@Autowired
	private EnrollmentRepository enrollmentRepository;

	@Autowired
	private LessonRepository lessonRepository;

	private MockMvc mockMvc;
	private Enrollment video45;
	private Enrollment oneLesson;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
		Student student = studentRepository.save(new Student("테스트 학생", CREATED));
		video45 = enrollmentRepository.save(new Enrollment(student, LessonType.VIDEO_45, 12, CREATED));
		oneLesson = enrollmentRepository.save(new Enrollment(student, LessonType.PHONE_20, 1, CREATED));
	}

	private ResultActions book(Long enrollmentId, String startAt) throws Exception {
		String body = """
				{ "enrollmentId": %d, "startAt": "%s" }
				""".formatted(enrollmentId, startAt);
		return mockMvc.perform(post("/api/lessons").contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private Long bookId(Long enrollmentId, String startAt) throws Exception {
		String location = book(enrollmentId, startAt).andExpect(status().isCreated())
				.andReturn().getResponse().getHeader("Location");
		return Long.valueOf(location.substring(location.lastIndexOf('/') + 1));
	}

	private ResultActions cancel(Long lessonId, String cancelledBy, String reason) throws Exception {
		String body = """
				{ "cancelledBy": "%s", "reason": "%s" }
				""".formatted(cancelledBy, reason);
		return mockMvc.perform(patch("/api/lessons/" + lessonId + "/cancel")
				.contentType(MediaType.APPLICATION_JSON).content(body));
	}

	@Test
	@DisplayName("200: 학생이 마감 전 취소 → CANCELLED, 차감 없음, 취소 시각 기록")
	void cancel_studentBeforeDeadline() throws Exception {
		Long id = bookId(video45.getId(), "2026-12-02T09:00:00+09:00");

		cancel(id, "STUDENT", "야근")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("CANCELLED"))
				.andExpect(jsonPath("$.charged").value(false))
				.andExpect(jsonPath("$.cancelledBy").value("STUDENT"))
				.andExpect(jsonPath("$.cancelReason").value("야근"))
				.andExpect(jsonPath("$.cancelledAt").value("2026-12-01T10:00:00+09:00"));
	}

	@Test
	@DisplayName("200: 학생이 마감 후 취소 → 차감")
	void cancel_studentAfterDeadline_charged() throws Exception {
		Lesson lesson = lessonRepository.save(new Lesson(video45, TONIGHT_21, CREATED));

		cancel(lesson.getId(), "STUDENT", "")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.charged").value(true));
	}

	@Test
	@DisplayName("200: 강사 사정 취소는 마감 후여도 차감 없음")
	void cancel_teacherAfterDeadline_notCharged() throws Exception {
		Lesson lesson = lessonRepository.save(new Lesson(video45, TONIGHT_21, CREATED));

		cancel(lesson.getId(), "TEACHER", "강사 개인 사정")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.charged").value(false))
				.andExpect(jsonPath("$.cancelledBy").value("TEACHER"));
	}

	@Test
	@DisplayName("409 LESSON_NOT_BOOKED: 이미 취소한 수업을 다시 취소")
	void cancel_twice() throws Exception {
		Long id = bookId(video45.getId(), "2026-12-02T09:00:00+09:00");
		cancel(id, "STUDENT", "").andExpect(status().isOk());

		cancel(id, "STUDENT", "")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("LESSON_NOT_BOOKED"));
	}

	@Test
	@DisplayName("409 LESSON_ALREADY_STARTED: 이미 시작한 수업은 취소 불가")
	void cancel_afterStart() throws Exception {
		Lesson lesson = lessonRepository.save(new Lesson(video45, TODAY_09, CREATED));

		cancel(lesson.getId(), "STUDENT", "")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("LESSON_ALREADY_STARTED"));
	}

	@Test
	@DisplayName("취소한 시간은 다시 예약할 수 있다")
	void cancelledSlot_canBeBookedAgain() throws Exception {
		Long id = bookId(video45.getId(), "2026-12-02T09:00:00+09:00");
		cancel(id, "STUDENT", "").andExpect(status().isOk());

		book(video45.getId(), "2026-12-02T09:00:00+09:00").andExpect(status().isCreated());
	}

	@Test
	@DisplayName("회차: 차감 없는 취소는 회차를 돌려준다 (1회 등록으로 다시 예약 가능)")
	void notChargedCancel_returnsLesson() throws Exception {
		Long id = bookId(oneLesson.getId(), "2026-12-02T21:00:00+09:00");
		cancel(id, "STUDENT", "").andExpect(status().isOk());

		book(oneLesson.getId(), "2026-12-03T21:00:00+09:00").andExpect(status().isCreated());
	}

	@Test
	@DisplayName("회차: 차감된 취소는 회차를 쓴다 (1회 등록으로 다시 예약 불가)")
	void chargedCancel_usesLesson() throws Exception {
		Lesson lesson = lessonRepository.save(new Lesson(oneLesson, TONIGHT_21, CREATED));
		cancel(lesson.getId(), "STUDENT", "").andExpect(jsonPath("$.charged").value(true));

		book(oneLesson.getId(), "2026-12-03T21:00:00+09:00")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("NO_LESSONS_LEFT"));
	}

	@Test
	@DisplayName("이력: 예약 → 취소가 순서대로 쌓이고 사유가 남는다")
	void history_bookedThenCancelled() throws Exception {
		Long id = bookId(video45.getId(), "2026-12-02T09:00:00+09:00");
		cancel(id, "STUDENT", "야근").andExpect(status().isOk());

		mockMvc.perform(get("/api/admin/lessons/" + id + "/history"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].action").value("BOOKED"))
				.andExpect(jsonPath("$[1].action").value("CANCELLED"))
				.andExpect(jsonPath("$[1].memo").value("야근"));
	}

	@Test
	@DisplayName("400 INVALID_REQUEST: 누구 사정인지 빠짐")
	void cancel_missingCancelledBy() throws Exception {
		Long id = bookId(video45.getId(), "2026-12-02T09:00:00+09:00");

		mockMvc.perform(patch("/api/lessons/" + id + "/cancel")
				.contentType(MediaType.APPLICATION_JSON).content("{ \"reason\": \"x\" }"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
	}

	@Test
	@DisplayName("404 LESSON_NOT_FOUND: 없는 수업 취소")
	void cancel_unknownLesson() throws Exception {
		cancel(999_999L, "STUDENT", "")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("LESSON_NOT_FOUND"));
	}

}
