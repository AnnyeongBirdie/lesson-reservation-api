package io.github.annyeongbirdie.lessonreservation.lesson;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import io.github.annyeongbirdie.lessonreservation.FixedClockConfiguration;
import io.github.annyeongbirdie.lessonreservation.TestcontainersConfiguration;
import io.github.annyeongbirdie.lessonreservation.common.ApiException;
import io.github.annyeongbirdie.lessonreservation.enrollment.Enrollment;
import io.github.annyeongbirdie.lessonreservation.enrollment.EnrollmentRepository;
import io.github.annyeongbirdie.lessonreservation.student.Student;
import io.github.annyeongbirdie.lessonreservation.student.StudentRepository;

/**
 * 두 요청이 "동시에" 같은 시간을 예약할 때 하나만 성공하는지 확인한다.
 *
 * 주의: 이 클래스에는 @Transactional을 붙이지 않는다.
 * 붙이면 테스트가 끝날 때 되돌리기(rollback)만 하고 커밋하지 않아서, 두 스레드가 서로의 저장을 보는 진짜 경합이 생기지 않는다.
 * 대신 테스트가 끝나면 만든 데이터를 직접 지운다 (다른 테스트에 남지 않게).
 *
 * "지금" = 2026-12-01(화) 10:00 서울 (FixedClockConfiguration).
 */
@Import({ TestcontainersConfiguration.class, FixedClockConfiguration.class })
@SpringBootTest
class ConcurrentBookingTest {

	private static final LocalDateTime CREATED = LocalDateTime.of(2026, 11, 28, 12, 0);

	/** 서로 겹치지 않는 10개 시각 (45분 수업 + 10분 간격을 넣어도 안 겹침). 경합은 타이밍에 따라 안 생길 수도 있어서 여러 번 시도한다. */
	private static final List<String> TIMES = List.of(
			"2026-12-02T09:00:00+09:00", "2026-12-02T10:00:00+09:00", "2026-12-02T11:00:00+09:00",
			"2026-12-02T21:00:00+09:00", "2026-12-02T22:00:00+09:00",
			"2026-12-03T09:00:00+09:00", "2026-12-03T10:00:00+09:00", "2026-12-03T11:00:00+09:00",
			"2026-12-03T21:00:00+09:00", "2026-12-03T22:00:00+09:00");

	@Autowired
	private LessonService lessonService;

	@Autowired
	private LessonRepository lessonRepository;

	@Autowired
	private LessonHistoryRepository historyRepository;

	@Autowired
	private EnrollmentRepository enrollmentRepository;

	@Autowired
	private StudentRepository studentRepository;

	@AfterEach
	void cleanUp() {
		// 다른 표를 가리키는 쪽부터 지운다: 이력 → 수업 → 수강 등록 → 학생
		historyRepository.deleteAll();
		lessonRepository.deleteAll();
		enrollmentRepository.deleteAll();
		studentRepository.deleteAll();
	}

	@Test
	@DisplayName("동시성: 서로 다른 학생 둘이 같은 시각을 동시에 예약하면 하나만 성공")
	void twoStudents_sameTime_onlyOneBooked() throws Exception {
		for (String time : TIMES) {
			Long first = newEnrollment("학생 A");
			Long second = newEnrollment("학생 B");

			List<String> results = bookAtTheSameTime(first, second, OffsetDateTime.parse(time));

			// TODO(마리): 이 시각의 결과를 검사한다.
			//  - results에는 두 요청의 결과가 들어 있다: 성공이면 "OK", 실패면 오류 코드 이름 (예: "LESSON_OVERLAP")
			//  - 무엇이 들어 있어야 "하나만 성공"인가? (순서는 어느 쪽이 먼저일지 모른다)
			//  - 실패 메시지에 어느 시각에서 틀렸는지 보이면 좋다 → assertThat(...).as(time)

			assertThat(results)
				.as(time)
				.containsExactlyInAnyOrder("OK", "LESSON_OVERLAP");
		}
	}

	private Long newEnrollment(String name) {
		Student student = studentRepository.save(new Student(name, CREATED));
		return enrollmentRepository.save(new Enrollment(student, LessonType.VIDEO_45, 12, CREATED)).getId();
	}

	/**
	 * 두 스레드를 준비시킨 뒤 같은 신호(go)로 동시에 출발시킨다.
	 * ready: 두 스레드가 모두 출발선에 섰는지 / go: 출발 신호 (한 번 내리면 기다리던 스레드가 함께 출발)
	 */
	private List<String> bookAtTheSameTime(Long enrollmentA, Long enrollmentB, OffsetDateTime start) throws Exception {
		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch go = new CountDownLatch(1);
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			List<Future<String>> futures = new ArrayList<>();
			for (Long enrollmentId : List.of(enrollmentA, enrollmentB)) {
				futures.add(pool.submit(() -> {
					ready.countDown();
					go.await();
					try {
						lessonService.book(enrollmentId, start);
						return "OK";
					} catch (ApiException e) {
						return e.getErrorCode().name();
					}
				}));
			}
			ready.await(); // 둘 다 출발선에 설 때까지 기다리고
			go.countDown(); // 동시에 출발

			List<String> results = new ArrayList<>();
			for (Future<String> future : futures) {
				results.add(future.get(30, TimeUnit.SECONDS)); // 잠금이 영원히 안 풀리면 30초 뒤 실패
			}
			return results;
		} finally {
			pool.shutdownNow();
		}
	}

}
