package io.github.annyeongbirdie.lessonreservation.block;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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

import com.jayway.jsonpath.JsonPath;

import io.github.annyeongbirdie.lessonreservation.FixedClockConfiguration;
import io.github.annyeongbirdie.lessonreservation.TestcontainersConfiguration;
import io.github.annyeongbirdie.lessonreservation.enrollment.Enrollment;
import io.github.annyeongbirdie.lessonreservation.enrollment.EnrollmentRepository;
import io.github.annyeongbirdie.lessonreservation.lesson.Lesson;
import io.github.annyeongbirdie.lessonreservation.lesson.LessonRepository;
import io.github.annyeongbirdie.lessonreservation.lesson.LessonType;
import io.github.annyeongbirdie.lessonreservation.student.Student;
import io.github.annyeongbirdie.lessonreservation.student.StudentRepository;

/**
 * 예약 차단 시간. "지금" = 2026-12-01(화) 10:00 서울.
 * 예시: 목요일(12/3) 09:00–11:30 영화.
 */
@Import({ TestcontainersConfiguration.class, FixedClockConfiguration.class })
@SpringBootTest
@Transactional
class BlockApiTest {

	private static final LocalDateTime CREATED = LocalDateTime.of(2026, 11, 28, 12, 0);
	private static final String THU_0900 = "2026-12-03T09:00:00+09:00";
	private static final String THU_1130 = "2026-12-03T11:30:00+09:00";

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

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
		Student student = studentRepository.save(new Student("테스트 학생", CREATED));
		video45 = enrollmentRepository.save(new Enrollment(student, LessonType.VIDEO_45, 12, CREATED));
	}

	private ResultActions block(String startAt, String endAt, boolean cancelConflicting, String reason) throws Exception {
		String body = """
				{ "startAt": "%s", "endAt": "%s", "memo": "영화", "cancelConflictingLessons": %s, "reason": %s }
				""".formatted(startAt, endAt, cancelConflicting, reason == null ? "null" : "\"" + reason + "\"");
		return mockMvc.perform(post("/api/admin/blocked-periods").contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private ResultActions book(String startAt) throws Exception {
		return mockMvc.perform(post("/api/lessons").contentType(MediaType.APPLICATION_JSON)
				.content("{ \"enrollmentId\": %d, \"startAt\": \"%s\" }".formatted(video45.getId(), startAt)));
	}

	private Long bookId(String startAt) throws Exception {
		String location = book(startAt).andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
		return Long.valueOf(location.substring(location.lastIndexOf('/') + 1));
	}

	@Test
	@DisplayName("201: 차단 생성, 관리자 목록에는 메모가 보인다")
	void create_and_list() throws Exception {
		block(THU_0900, THU_1130, false, null)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.memo").value("영화"))
				.andExpect(jsonPath("$.cancelledLessons.length()").value(0));

		mockMvc.perform(get("/api/admin/blocked-periods"))
				.andExpect(jsonPath("$[0].startAt").value(THU_0900))
				.andExpect(jsonPath("$[0].endAt").value(THU_1130))
				.andExpect(jsonPath("$[0].memo").value("영화"));
	}

	@Test
	@DisplayName("409 TIME_UNAVAILABLE: 차단 시간 안 예약은 거절, 이유(메모)는 알리지 않음")
	void booking_insideBlock_rejectedWithoutReason() throws Exception {
		block(THU_0900, THU_1130, false, null).andExpect(status().isCreated());

		book("2026-12-03T10:00:00+09:00")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("TIME_UNAVAILABLE"))
				.andExpect(content().string(not(containsString("영화"))));
	}

	@Test
	@DisplayName("201: 차단 끝(11:30)에 바로 시작하는 수업은 허용 (차단과 수업 사이 buffer 없음)")
	void booking_rightAfterBlock_allowed() throws Exception {
		block(THU_0900, THU_1130, false, null).andExpect(status().isCreated());

		book(THU_1130).andExpect(status().isCreated());
	}

	@Test
	@DisplayName("(가) 409 BLOCK_CONFLICTS_WITH_LESSONS: 겹치는 수업 목록을 돌려주고 아무것도 바꾸지 않음")
	void conflict_rejectedByDefault() throws Exception {
		Long lessonId = bookId("2026-12-03T10:00:00+09:00");

		block(THU_0900, THU_1130, false, null)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("BLOCK_CONFLICTS_WITH_LESSONS"))
				.andExpect(jsonPath("$.details[0].id").value(lessonId.intValue()));

		mockMvc.perform(get("/api/admin/blocked-periods")).andExpect(jsonPath("$.length()").value(0));
		mockMvc.perform(get("/api/lessons/" + lessonId)).andExpect(jsonPath("$.status").value("BOOKED"));
	}

	@Test
	@DisplayName("(나) 201: 겹치는 수업을 강사 사정으로 취소(차감 없음)하고 차단 생성, 이력 남음")
	void conflict_cancelledAsTeacher() throws Exception {
		Long lessonId = bookId("2026-12-03T10:00:00+09:00");

		block(THU_0900, THU_1130, true, "강사 개인 사정")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.cancelledLessons[0].id").value(lessonId.intValue()))
				.andExpect(jsonPath("$.cancelledLessons[0].status").value("CANCELLED"))
				.andExpect(jsonPath("$.cancelledLessons[0].cancelledBy").value("TEACHER"))
				.andExpect(jsonPath("$.cancelledLessons[0].charged").value(false))
				.andExpect(jsonPath("$.cancelledLessons[0].cancelReason").value("강사 개인 사정"));

		mockMvc.perform(get("/api/admin/lessons/" + lessonId + "/history"))
				.andExpect(jsonPath("$[1].action").value("CANCELLED"));
	}

	@Test
	@DisplayName("(나) 400 BLOCK_REASON_REQUIRED: 수업을 취소하려면 사유가 필요")
	void conflict_cancelWithoutReason() throws Exception {
		bookId("2026-12-03T10:00:00+09:00");

		block(THU_0900, THU_1130, true, null)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("BLOCK_REASON_REQUIRED"));
	}

	@Test
	@DisplayName("(나) 409 LESSON_ALREADY_STARTED: 이미 시작한 수업이 겹치면 차단도 취소도 하지 않음")
	void conflict_withStartedLesson_nothingChanges() throws Exception {
		Lesson started = lessonRepository.save(new Lesson(video45, LocalDateTime.of(2026, 12, 1, 9, 0), CREATED));

		block("2026-12-01T09:00:00+09:00", "2026-12-01T11:00:00+09:00", true, "강사 개인 사정")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("LESSON_ALREADY_STARTED"));

		mockMvc.perform(get("/api/admin/blocked-periods")).andExpect(jsonPath("$.length()").value(0));
		mockMvc.perform(get("/api/lessons/" + started.getId())).andExpect(jsonPath("$.status").value("BOOKED"));
	}

	@Test
	@DisplayName("400 INVALID_BLOCK_PERIOD: 끝이 시작보다 앞섬 / 10분 단위 아님")
	void invalidPeriod() throws Exception {
		block(THU_1130, THU_0900, false, null)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_BLOCK_PERIOD"));
		block(THU_0900, "2026-12-03T11:25:00+09:00", false, null)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_BLOCK_PERIOD"));
	}

	@Test
	@DisplayName("204: 차단을 지우면 그 시간에 다시 예약할 수 있다")
	void delete_thenBookable() throws Exception {
		String body = block(THU_0900, THU_1130, false, null).andReturn().getResponse().getContentAsString();
		Long blockId = ((Number) JsonPath.read(body, "$.id")).longValue();

		mockMvc.perform(delete("/api/admin/blocked-periods/" + blockId)).andExpect(status().isNoContent());

		book("2026-12-03T10:00:00+09:00").andExpect(status().isCreated());
	}

	@Test
	@DisplayName("404 BLOCK_NOT_FOUND: 없는 차단 삭제")
	void delete_unknown() throws Exception {
		mockMvc.perform(delete("/api/admin/blocked-periods/999999"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("BLOCK_NOT_FOUND"));
	}

	@Test
	@DisplayName("409 TIME_UNAVAILABLE: 차단 시간으로 일시 변경도 거절")
	void reschedule_intoBlock_rejected() throws Exception {
		Long lessonId = bookId("2026-12-02T09:00:00+09:00");
		block(THU_0900, THU_1130, false, null).andExpect(status().isCreated());

		mockMvc.perform(patch("/api/lessons/" + lessonId + "/reschedule").contentType(MediaType.APPLICATION_JSON)
				.content("{ \"startAt\": \"2026-12-03T10:00:00+09:00\" }"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("TIME_UNAVAILABLE"));
	}

}
