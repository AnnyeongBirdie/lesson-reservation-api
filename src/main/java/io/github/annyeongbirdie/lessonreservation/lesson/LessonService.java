package io.github.annyeongbirdie.lessonreservation.lesson;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.annyeongbirdie.lessonreservation.block.BlockedPeriodRepository;
import io.github.annyeongbirdie.lessonreservation.common.ApiException;
import io.github.annyeongbirdie.lessonreservation.common.ErrorCode;
import io.github.annyeongbirdie.lessonreservation.enrollment.Enrollment;
import io.github.annyeongbirdie.lessonreservation.enrollment.EnrollmentRepository;
import io.github.annyeongbirdie.lessonreservation.schedule.ScheduleLocker;

@Service
public class LessonService {

	private final LessonRepository lessonRepository;
	private final LessonHistoryRepository historyRepository;
	private final EnrollmentRepository enrollmentRepository;
	private final BlockedPeriodRepository blockRepository;
	private final ScheduleLocker scheduleLocker;
	private final Clock clock;

	public LessonService(LessonRepository lessonRepository, LessonHistoryRepository historyRepository,
			EnrollmentRepository enrollmentRepository, BlockedPeriodRepository blockRepository,
			ScheduleLocker scheduleLocker, Clock clock) {
		this.lessonRepository = lessonRepository;
		this.historyRepository = historyRepository;
		this.enrollmentRepository = enrollmentRepository;
		this.blockRepository = blockRepository;
		this.scheduleLocker = scheduleLocker;
		this.clock = clock;
	}

	/**
	 * 예약. 검사 순서: 등록 있음(404) → 시간 규칙(400) → 마감(400) → 남은 회차(409) → 겹침·buffer(409).
	 * 동시 요청: 맨 처음에 일정 잠금을 얻는다 → 같은 시간을 노린 두 요청 중 뒤 요청은 앞 요청의 저장을 보고 409.
	 */
	@Transactional
	public LessonResponse book(Long enrollmentId, OffsetDateTime requestedStart) {
		scheduleLocker.lock(); // 반드시 첫 줄: 잠금보다 먼저 읽으면 옛 스냅샷을 본다 (ScheduleLocker 설명)
		Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
				.orElseThrow(() -> new ApiException(ErrorCode.ENROLLMENT_NOT_FOUND));

		LocalDateTime start = toSeoul(requestedStart);
		Instant now = clock.instant();

		validateSlotRules(start, enrollment.getLessonType(), now);
		if (lessonRepository.countUsedLessons(enrollmentId) >= enrollment.getTotalLessons()) {
			throw new ApiException(ErrorCode.NO_LESSONS_LEFT);
		}
		validateNoOverlap(start, enrollment.getLessonType(), null);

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

	/**
	 * 일시 변경. 원래 수업의 마감 전에만 가능하고 차감하지 않는다.
	 * 새 시각은 새 예약과 같은 규칙(10분 단위, 평일, 시간대, 새 날짜의 마감, 겹침·buffer)을 지킨다.
	 * 겹침 검사에서 자기 자신은 뺀다 (같은 날 30분 미루기 같은 경우).
	 */
	@Transactional
	public LessonResponse reschedule(Long lessonId, OffsetDateTime requestedStart) {
		scheduleLocker.lock(); // 반드시 첫 줄 (book과 같은 이유)
		Lesson lesson = findLesson(lessonId);
		Instant now = clock.instant();
		LocalDateTime nowInSeoul = LocalDateTime.ofInstant(now, BookingTimePolicy.SEOUL);

		if (lesson.getStatus() != LessonStatus.BOOKED) {
			throw new ApiException(ErrorCode.LESSON_NOT_BOOKED);
		}
		if (!nowInSeoul.isBefore(lesson.getStartAt())) {
			throw new ApiException(ErrorCode.LESSON_ALREADY_STARTED);
		}
		if (!BookingTimePolicy.isBeforeDeadline(lesson.getStartAt(), now)) {
			throw new ApiException(ErrorCode.RESCHEDULE_DEADLINE_PASSED);
		}

		LocalDateTime newStart = toSeoul(requestedStart);
		LessonType type = lesson.getEnrollment().getLessonType();
		validateSlotRules(newStart, type, now);
		validateNoOverlap(newStart, type, lesson.getId());

		LocalDateTime oldStart = lesson.getStartAt();
		lesson.reschedule(newStart);
		historyRepository.save(new LessonHistory(lesson, LessonAction.RESCHEDULED, oldStart.toString(),
				newStart.toString(), null, nowInSeoul));
		return LessonResponse.from(lesson);
	}

	/** 완료 표시 (관리자). 시작한 수업만. 차감. */
	@Transactional
	public LessonResponse complete(Long lessonId) {
		Lesson lesson = findStartedBookedLesson(lessonId);
		lesson.complete();
		saveHistory(lesson, LessonAction.COMPLETED);
		return LessonResponse.from(lesson);
	}

	/** 무단 결석 표시 (관리자만). 시작한 수업만. 차감. */
	@Transactional
	public LessonResponse markNoShow(Long lessonId) {
		Lesson lesson = findStartedBookedLesson(lessonId);
		lesson.markNoShow();
		saveHistory(lesson, LessonAction.NO_SHOW);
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

	/** 시간 규칙: 10분 단위(400) → 평일(400) → 시간대(400) → 마감(400) */
	private void validateSlotRules(LocalDateTime start, LessonType type, Instant now) {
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
	}

	/**
	 * 다른 예약 수업과 겹치거나 10분 buffer를 침범하면 409 LESSON_OVERLAP.
	 * 예약 차단 시간과 겹치면 409 TIME_UNAVAILABLE. excludeLessonId는 일시 변경 때 자기 자신.
	 */
	private void validateNoOverlap(LocalDateTime start, LessonType type, Long excludeLessonId) {
		LocalDateTime end = start.plus(type.duration());
		// DB에서 후보를 좁힌 다음, 판단은 OverlapPolicy 한 곳에서 한다 (빈 시간 조회와 같은 식)
		boolean overlaps = lessonRepository.findOverlapping(LessonStatus.BOOKED,
				start.minus(OverlapPolicy.LESSON_BUFFER), end.plus(OverlapPolicy.LESSON_BUFFER)).stream()
				.filter(other -> !other.getId().equals(excludeLessonId))
				.anyMatch(other -> OverlapPolicy.conflictsWithLesson(start, end, other.getStartAt(), other.getEndAt()));
		if (overlaps) {
			throw new ApiException(ErrorCode.LESSON_OVERLAP);
		}
		// 차단 시간과는 buffer 없이 비교한다. 이유(메모)는 알리지 않는다.
		boolean blocked = blockRepository.findOverlapping(start, end).stream()
				.anyMatch(block -> OverlapPolicy.conflictsWithBlock(start, end, block.getStartAt(), block.getEndAt()));
		if (blocked) {
			throw new ApiException(ErrorCode.TIME_UNAVAILABLE);
		}
	}

	private Lesson findStartedBookedLesson(Long lessonId) {
		Lesson lesson = findLesson(lessonId);
		if (lesson.getStatus() != LessonStatus.BOOKED) {
			throw new ApiException(ErrorCode.LESSON_NOT_BOOKED);
		}
		LocalDateTime nowInSeoul = LocalDateTime.ofInstant(clock.instant(), BookingTimePolicy.SEOUL);
		if (nowInSeoul.isBefore(lesson.getStartAt())) {
			throw new ApiException(ErrorCode.LESSON_NOT_STARTED);
		}
		return lesson;
	}

	private void saveHistory(Lesson lesson, LessonAction action) {
		LocalDateTime nowInSeoul = LocalDateTime.ofInstant(clock.instant(), BookingTimePolicy.SEOUL);
		historyRepository.save(new LessonHistory(lesson, action, LessonStatus.BOOKED.name(),
				lesson.getStatus() + ", charged=" + lesson.isCharged(), null, nowInSeoul));
	}

	private static LocalDateTime toSeoul(OffsetDateTime time) {
		return time.atZoneSameInstant(BookingTimePolicy.SEOUL).toLocalDateTime();
	}

	private Lesson findLesson(Long lessonId) {
		return lessonRepository.findById(lessonId)
				.orElseThrow(() -> new ApiException(ErrorCode.LESSON_NOT_FOUND));
	}

}
