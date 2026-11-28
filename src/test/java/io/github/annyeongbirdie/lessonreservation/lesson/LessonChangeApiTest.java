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
 * 완료·무단 결석 표시(관리자), 일시 변경.
 * "지금" = 2026-12-01(화) 10:00 서울.
 */
@Import({ TestcontainersConfiguration.class, FixedClockConfiguration.class })
@SpringBootTest
@Transactional
class LessonChangeApiTest {

	private static final LocalDateTime CREATED = LocalDateTime.of(2026, 11, 28, 12, 0);
	private static final LocalDateTime TODAY_09 = LocalDateTime.of(2026, 12, 1, 9, 0); // 이미 시작함
	private static final LocalDateTime TONIGHT_21 = LocalDateTime.of(2026, 12, 1, 21, 0); // 마감 지남, 아직 시작 전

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
		return mockMvc.perform(post("/api/lessons").contentType(MediaType.APPLICATION_JSON)
				.content("{ \"enrollmentId\": %d, \"startAt\": \"%s\" }".formatted(enrollmentId, startAt)));
	}

	private Long bookId(Long enrollmentId, String startAt) throws Exception {
		String location = book(enrollmentId, startAt).andExpect(status().isCreated())
				.andReturn().getResponse().getHeader("Location");
		return Long.valueOf(location.substring(location.lastIndexOf('/') + 1));
	}

	private ResultActions reschedule(Long lessonId, String startAt) throws Exception {
		return mockMvc.perform(patch("/api/lessons/" + lessonId + "/reschedule").contentType(MediaType.APPLICATION_JSON)
				.content("{ \"startAt\": \"%s\" }".formatted(startAt)));
	}

	private ResultActions adminPatch(Long lessonId, String action) throws Exception {
		return mockMvc.perform(patch("/api/admin/lessons/" + lessonId + "/" + action));
	}

	// ── 완료 ──

	@Test
	@DisplayName("완료 200: 시작한 수업 → COMPLETED, 차감, 이력")
	void complete_startedLesson() throws Exception {
		Lesson lesson = lessonRepository.save(new Lesson(video45, TODAY_09, CREATED));

		adminPatch(lesson.getId(), "complete")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("COMPLETED"))
				.andExpect(jsonPath("$.charged").value(true));
		mockMvc.perform(get("/api/admin/lessons/" + lesson.getId() + "/history"))
				.andExpect(jsonPath("$[0].action").value("COMPLETED"));
	}

	@Test
	@DisplayName("완료 409 LESSON_NOT_STARTED: 아직 시작 안 한 수업")
	void complete_notStarted() throws Exception {
		Long id = bookId(video45.getId(), "2026-12-02T09:00:00+09:00");

		adminPatch(id, "complete")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("LESSON_NOT_STARTED"));
	}

	@Test
	@DisplayName("완료 409 LESSON_NOT_BOOKED: 취소된 수업")
	void complete_cancelled() throws Exception {
		Long id = bookId(video45.getId(), "2026-12-02T09:00:00+09:00");
		mockMvc.perform(patch("/api/lessons/" + id + "/cancel").contentType(MediaType.APPLICATION_JSON)
				.content("{ \"cancelledBy\": \"STUDENT\" }")).andExpect(status().isOk());

		adminPatch(id, "complete")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("LESSON_NOT_BOOKED"));
	}

	// ── 무단 결석 ──

	@Test
	@DisplayName("무단 결석 200: 시작한 수업 → NO_SHOW, 차감")
	void noShow_startedLesson() throws Exception {
		Lesson lesson = lessonRepository.save(new Lesson(video45, TODAY_09, CREATED));

		adminPatch(lesson.getId(), "no-show")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("NO_SHOW"))
				.andExpect(jsonPath("$.charged").value(true));
	}

	@Test
	@DisplayName("무단 결석은 회차를 쓴다 (1회 등록으로 다시 예약 불가)")
	void noShow_usesLesson() throws Exception {
		Lesson lesson = lessonRepository.save(new Lesson(oneLesson, TODAY_09, CREATED));
		adminPatch(lesson.getId(), "no-show").andExpect(status().isOk());

		book(oneLesson.getId(), "2026-12-03T21:00:00+09:00")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("NO_LESSONS_LEFT"));
	}

	// ── 일시 변경 ──

	@Test
	@DisplayName("일시 변경 200: 수 09:00 → 목 09:00, 차감 없음, 이력에 전후 일시")
	void reschedule_success() throws Exception {
		Long id = bookId(video45.getId(), "2026-12-02T09:00:00+09:00");

		reschedule(id, "2026-12-03T09:00:00+09:00")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.startAt").value("2026-12-03T09:00:00+09:00"))
				.andExpect(jsonPath("$.endAt").value("2026-12-03T09:45:00+09:00"))
				.andExpect(jsonPath("$.status").value("BOOKED"))
				.andExpect(jsonPath("$.charged").value(false));
		mockMvc.perform(get("/api/admin/lessons/" + id + "/history"))
				.andExpect(jsonPath("$[1].action").value("RESCHEDULED"))
				.andExpect(jsonPath("$[1].beforeValue").value("2026-12-02T09:00"))
				.andExpect(jsonPath("$[1].afterValue").value("2026-12-03T09:00"));
	}

	@Test
	@DisplayName("일시 변경 200: 같은 날 30분 미루기 (자기 자신과는 겹침으로 보지 않음)")
	void reschedule_overlapsOnlyItself() throws Exception {
		Long id = bookId(video45.getId(), "2026-12-02T09:00:00+09:00");

		reschedule(id, "2026-12-02T09:30:00+09:00")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.startAt").value("2026-12-02T09:30:00+09:00"));
	}

	@Test
	@DisplayName("일시 변경 409 LESSON_OVERLAP: 다른 수업과 겹침")
	void reschedule_overlapsOther() throws Exception {
		bookId(video45.getId(), "2026-12-02T10:00:00+09:00");
		Long id = bookId(video45.getId(), "2026-12-02T11:00:00+09:00");

		reschedule(id, "2026-12-02T10:30:00+09:00")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("LESSON_OVERLAP"));
	}

	@Test
	@DisplayName("일시 변경 400 OUTSIDE_BOOKING_HOURS: 새 시각이 시간대 밖")
	void reschedule_outsideHours() throws Exception {
		Long id = bookId(video45.getId(), "2026-12-02T09:00:00+09:00");

		reschedule(id, "2026-12-03T15:00:00+09:00")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("OUTSIDE_BOOKING_HOURS"));
	}

	@Test
	@DisplayName("일시 변경 400 PAST_DEADLINE: 새 시각의 마감이 이미 지남")
	void reschedule_newTimePastDeadline() throws Exception {
		Long id = bookId(video45.getId(), "2026-12-02T09:00:00+09:00");

		reschedule(id, "2026-12-01T21:00:00+09:00")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("PAST_DEADLINE"));
	}

	@Test
	@DisplayName("일시 변경 409 RESCHEDULE_DEADLINE_PASSED: 원래 수업의 마감이 지남")
	void reschedule_originalPastDeadline() throws Exception {
		Lesson lesson = lessonRepository.save(new Lesson(video45, TONIGHT_21, CREATED));

		reschedule(lesson.getId(), "2026-12-03T21:00:00+09:00")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("RESCHEDULE_DEADLINE_PASSED"));
	}

	@Test
	@DisplayName("일시 변경 409 LESSON_NOT_BOOKED: 취소된 수업")
	void reschedule_cancelled() throws Exception {
		Long id = bookId(video45.getId(), "2026-12-02T09:00:00+09:00");
		mockMvc.perform(patch("/api/lessons/" + id + "/cancel").contentType(MediaType.APPLICATION_JSON)
				.content("{ \"cancelledBy\": \"STUDENT\" }")).andExpect(status().isOk());

		reschedule(id, "2026-12-03T09:00:00+09:00")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("LESSON_NOT_BOOKED"));
	}

}
