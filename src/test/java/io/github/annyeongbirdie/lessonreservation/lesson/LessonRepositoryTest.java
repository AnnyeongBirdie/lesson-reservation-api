package io.github.annyeongbirdie.lessonreservation.lesson;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import io.github.annyeongbirdie.lessonreservation.TestcontainersConfiguration;
import io.github.annyeongbirdie.lessonreservation.enrollment.Enrollment;
import io.github.annyeongbirdie.lessonreservation.enrollment.EnrollmentRepository;
import io.github.annyeongbirdie.lessonreservation.student.Student;
import io.github.annyeongbirdie.lessonreservation.student.StudentRepository;

/**
 * 실제 MySQL 8.4(Testcontainers)에 저장하고 겹침 조회를 확인한다.
 * 테스트마다 끝나면 되돌린다(@Transactional) → 테스트끼리 데이터가 섞이지 않는다.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class LessonRepositoryTest {

	private static final LocalDateTime CREATED = LocalDateTime.of(2026, 11, 28, 12, 0);

	@Autowired
	private StudentRepository studentRepository;

	@Autowired
	private EnrollmentRepository enrollmentRepository;

	@Autowired
	private LessonRepository lessonRepository;

	private Enrollment video45;

	@BeforeEach
	void setUp() {
		Student student = studentRepository.save(new Student("테스트 학생", CREATED));
		video45 = enrollmentRepository.save(new Enrollment(student, LessonType.VIDEO_45, 12, CREATED));
	}

	/** 새 수업 [start, start+길이)에 10분 buffer를 붙여 겹치는 BOOKED 수업을 찾는다. */
	private List<Lesson> overlapsWithBuffer(LocalDateTime start, LessonType type) {
		LocalDateTime end = start.plus(type.duration());
		return lessonRepository.findOverlapping(LessonStatus.BOOKED, start.minusMinutes(10), end.plusMinutes(10));
	}

	@Test
	@DisplayName("저장: 끝나는 시각이 수업 길이로 계산되고 상태는 BOOKED")
	void save_calculatesEndAndBooked() {
		Lesson saved = lessonRepository.save(new Lesson(video45, LocalDateTime.of(2026, 12, 2, 9, 0), CREATED));

		Lesson found = lessonRepository.findById(saved.getId()).orElseThrow();
		assertThat(found.getEndAt()).isEqualTo(LocalDateTime.of(2026, 12, 2, 9, 45));
		assertThat(found.getStatus()).isEqualTo(LessonStatus.BOOKED);
		assertThat(found.isCharged()).isFalse();
	}

	@Test
	@DisplayName("겹침+buffer: 09:00–09:45 수업 뒤 09:50 시작은 겹침")
	void buffer_0950_overlaps() {
		lessonRepository.save(new Lesson(video45, LocalDateTime.of(2026, 12, 2, 9, 0), CREATED));

		assertThat(overlapsWithBuffer(LocalDateTime.of(2026, 12, 2, 9, 50), LessonType.VIDEO_45)).hasSize(1);
	}

	@Test
	@DisplayName("겹침+buffer: 09:00–09:45 수업 뒤 09:55 시작은 겹치지 않음 (buffer 딱 10분)")
	void buffer_0955_doesNotOverlap() {
		lessonRepository.save(new Lesson(video45, LocalDateTime.of(2026, 12, 2, 9, 0), CREATED));

		assertThat(overlapsWithBuffer(LocalDateTime.of(2026, 12, 2, 9, 55), LessonType.VIDEO_45)).isEmpty();
	}

	@Test
	@DisplayName("겹침+buffer: 10:00–10:45 수업 앞 09:10 시작(09:55 종료)은 겹침 (간격 5분)")
	void buffer_before_0910_overlaps() {
		lessonRepository.save(new Lesson(video45, LocalDateTime.of(2026, 12, 2, 10, 0), CREATED));

		assertThat(overlapsWithBuffer(LocalDateTime.of(2026, 12, 2, 9, 10), LessonType.VIDEO_45)).hasSize(1);
	}

	@Test
	@DisplayName("겹침+buffer: 10:00–10:45 수업 앞 09:05 시작(09:50 종료)은 겹치지 않음 (간격 딱 10분)")
	void buffer_before_0905_doesNotOverlap() {
		lessonRepository.save(new Lesson(video45, LocalDateTime.of(2026, 12, 2, 10, 0), CREATED));

		assertThat(overlapsWithBuffer(LocalDateTime.of(2026, 12, 2, 9, 5), LessonType.VIDEO_45)).isEmpty();
	}

	@Test
	@DisplayName("겹침: 다른 날 같은 시각은 겹치지 않음")
	void otherDay_doesNotOverlap() {
		lessonRepository.save(new Lesson(video45, LocalDateTime.of(2026, 12, 2, 9, 0), CREATED));

		assertThat(overlapsWithBuffer(LocalDateTime.of(2026, 12, 3, 9, 0), LessonType.VIDEO_45)).isEmpty();
	}

}
