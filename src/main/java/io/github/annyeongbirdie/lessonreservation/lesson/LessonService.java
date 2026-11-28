package io.github.annyeongbirdie.lessonreservation.lesson;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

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
	private final LessonHistoryRepository historyRepository;
	private final EnrollmentRepository enrollmentRepository;
	private final Clock clock;

	public LessonService(LessonRepository lessonRepository, LessonHistoryRepository historyRepository,
			EnrollmentRepository enrollmentRepository, Clock clock) {
		this.lessonRepository = lessonRepository;
		this.historyRepository = historyRepository;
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

		LocalDateTime nowInSeoul = LocalDateTime.ofInstant(now, BookingTimePolicy.SEOUL);
		Lesson saved = lessonRepository.save(new Lesson(enrollment, start, nowInSeoul));
		historyRepository.save(new LessonHistory(saved, LessonAction.BOOKED, null, start.toString(), null, nowInSeoul));
		return LessonResponse.from(saved);
	}

	/**
	 * 취소. 예약 상태(BOOKED)이고 아직 시작 전인 수업만.
	 * 차감: 학생이 마감(전날 18:00) 후 취소하면 차감. 마감 전 학생 취소, 강사 사정 취소는 차감 없음.
	 */
	@Transactional
	public LessonResponse cancel(Long lessonId, CancelledBy cancelledBy, String reason) {
		Lesson lesson = findLesson(lessonId);
		Instant now = clock.instant();
		LocalDateTime nowInSeoul = LocalDateTime.ofInstant(now, BookingTimePolicy.SEOUL);

		if (lesson.getStatus() != LessonStatus.BOOKED) {
			throw new ApiException(ErrorCode.LESSON_NOT_BOOKED);
		}
		if (!nowInSeoul.isBefore(lesson.getStartAt())) {
			throw new ApiException(ErrorCode.LESSON_ALREADY_STARTED);
		}

		boolean charged = BookingTimePolicy.isChargedOnCancel(cancelledBy, lesson.getStartAt(), now);
		lesson.cancel(cancelledBy, reason, nowInSeoul, charged);
		historyRepository.save(new LessonHistory(lesson, LessonAction.CANCELLED, LessonStatus.BOOKED.name(),
				"CANCELLED by " + cancelledBy + ", charged=" + charged, reason, nowInSeoul));
		return LessonResponse.from(lesson);
	}

	@Transactional(readOnly = true)
	public LessonResponse get(Long lessonId) {
		return LessonResponse.from(findLesson(lessonId)); // 트랜잭션 안에서 DTO로 옮긴다 → LAZY 연관도 안전하게 읽힌다
	}

	@Transactional(readOnly = true)
	public List<LessonHistoryResponse> history(Long lessonId) {
		findLesson(lessonId); // 없는 수업이면 404
		return historyRepository.findByLessonIdOrderByIdAsc(lessonId).stream()
				.map(LessonHistoryResponse::from)
				.toList();
	}

	private Lesson findLesson(Long lessonId) {
		return lessonRepository.findById(lessonId)
				.orElseThrow(() -> new ApiException(ErrorCode.LESSON_NOT_FOUND));
	}

}
