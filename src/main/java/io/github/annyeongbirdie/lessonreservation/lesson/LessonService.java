package io.github.annyeongbirdie.lessonreservation.lesson;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.annyeongbirdie.lessonreservation.common.ApiException;
import io.github.annyeongbirdie.lessonreservation.common.ErrorCode;
import io.github.annyeongbirdie.lessonreservation.enrollment.Enrollment;
import io.github.annyeongbirdie.lessonreservation.enrollment.EnrollmentRepository;

@Service
public class LessonService {

	private static final int BUFFER_MINUTES = 10;

	private final LessonRepository lessonRepository;
	private final EnrollmentRepository enrollmentRepository;
	private final Clock clock;

	public LessonService(LessonRepository lessonRepository, EnrollmentRepository enrollmentRepository, Clock clock) {
		this.lessonRepository = lessonRepository;
		this.enrollmentRepository = enrollmentRepository;
		this.clock = clock;
	}

	/**
	 * 예약. 검사 순서: 등록 있음(404) → 시간 규칙(400) → 마감(400) → 남은 회차(409) → 겹침·buffer(409).
	 * 알려진 한계: 같은 시간에 두 요청이 동시에 들어오면 둘 다 통과할 수 있다 (DB 잠금은 나중에).
	 */
	@Transactional
	public LessonResponse book(Long enrollmentId, OffsetDateTime requestedStart) {
		Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
				.orElseThrow(() -> new ApiException(ErrorCode.ENROLLMENT_NOT_FOUND));

		LocalDateTime start = requestedStart.atZoneSameInstant(BookingTimePolicy.SEOUL).toLocalDateTime();
		LessonType type = enrollment.getLessonType();
		Instant now = clock.instant();

		if (!BookingTimePolicy.isOnTenMinuteStep(start)) {
			throw new ApiException(ErrorCode.INVALID_START_TIME);
		}
		if (!BookingTimePolicy.isWeekday(start.toLocalDate())) {
			throw new ApiException(ErrorCode.NOT_A_WEEKDAY);
		}
		if (!BookingTimePolicy.fitsInBookingHours(start, type)) {
			throw new ApiException(ErrorCode.OUTSIDE_BOOKING_HOURS);
		}
		if (!BookingTimePolicy.isBeforeDeadline(start, now)) {
			throw new ApiException(ErrorCode.PAST_DEADLINE);
		}
		if (lessonRepository.countUsedLessons(enrollmentId) >= enrollment.getTotalLessons()) {
			throw new ApiException(ErrorCode.NO_LESSONS_LEFT);
		}
		LocalDateTime end = start.plus(type.duration());
		boolean overlaps = !lessonRepository.findOverlapping(LessonStatus.BOOKED,
				start.minusMinutes(BUFFER_MINUTES), end.plusMinutes(BUFFER_MINUTES)).isEmpty();
		if (overlaps) {
			throw new ApiException(ErrorCode.LESSON_OVERLAP);
		}

		LocalDateTime createdAt = LocalDateTime.ofInstant(now, BookingTimePolicy.SEOUL);
		Lesson saved = lessonRepository.save(new Lesson(enrollment, start, createdAt));
		return LessonResponse.from(saved);
	}

	@Transactional(readOnly = true)
	public LessonResponse get(Long lessonId) {
		Lesson lesson = lessonRepository.findById(lessonId)
				.orElseThrow(() -> new ApiException(ErrorCode.LESSON_NOT_FOUND));
		return LessonResponse.from(lesson); // 트랜잭션 안에서 DTO로 옮긴다 → LAZY 연관도 안전하게 읽힌다
	}

}
