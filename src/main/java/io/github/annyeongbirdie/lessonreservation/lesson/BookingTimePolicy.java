package io.github.annyeongbirdie.lessonreservation.lesson;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

/**
 * 예약 시간 규칙. DB 없이 "이 시각에 예약할 수 있나?"만 판단한다.
 * 모든 수업 시각은 서울 시간(LocalDateTime)으로 다룬다.
 */
public final class BookingTimePolicy {

	public static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

	private static final LocalTime MORNING_START = LocalTime.of(9, 0);
	private static final LocalTime MORNING_END = LocalTime.of(13, 0);
	private static final LocalTime EVENING_START = LocalTime.of(21, 0);
	private static final LocalTime EVENING_END = LocalTime.of(23, 0);
	private static final LocalTime DEADLINE_TIME = LocalTime.of(18, 0);

	private BookingTimePolicy() {
	}

	/** 시작 시각이 10분 단위인가 (09:00, 09:10 …). 초와 나노초도 0이어야 한다. */
	public static boolean isOnTenMinuteStep(LocalDateTime start) {
		return start.getMinute() % 10 == 0
				&& start.getSecond() == 0
				&& start.getNano() == 0;
	}

	/** 평일(월–금)인가. */
	public static boolean isWeekday(LocalDate date) {
		DayOfWeek day = date.getDayOfWeek();
		return day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY;
	}

	/**
	 * 수업이 시작부터 끝까지 예약 가능 시간대(09:00–13:00, 21:00–23:00) 안에 들어가는가.
	 * 끝나는 시각이 시간대의 끝과 같으면 허용한다 (예: 12:15 시작 45분 → 13:00 종료 허용).
	 */
	public static boolean fitsInBookingHours(LocalDateTime start, LessonType type) {
		LocalDateTime end = start.plus(type.duration());
		if (!end.toLocalDate().equals(start.toLocalDate())) {
			return false; // 자정을 넘기는 수업은 시간만 비교하면 오판할 수 있어 먼저 거절한다
		}
		LocalTime startTime = start.toLocalTime();
		LocalTime endTime = end.toLocalTime();
		return fitsIn(startTime, endTime, MORNING_START, MORNING_END)
				|| fitsIn(startTime, endTime, EVENING_START, EVENING_END);
	}

	/**
	 * 마감(수업 날짜의 전날 18:00, 서울 시간) 전인가. 18:00:00 정각은 허용한다.
	 * now는 시간대가 없는 한 순간(Instant)으로 받는다. 서버 시간대가 UTC여도 서울 시간으로 바꿔서 판단해야 한다.
	 */
	public static boolean isBeforeDeadline(LocalDateTime lessonStart, Instant now) {
		LocalDateTime deadline = lessonStart.toLocalDate().minusDays(1).atTime(DEADLINE_TIME);
		Instant deadlineInstant = deadline.atZone(SEOUL).toInstant();
		return !now.isAfter(deadlineInstant); // "18:00까지(포함)" = now <= 마감
	}

	/**
	 * 취소할 때 수강 횟수에서 차감하는가.
	 * 학생이 마감(전날 18:00) 후에 취소하면 차감. 마감 전 학생 취소와 강사 사정 취소는 차감하지 않는다.
	 */
	public static boolean isChargedOnCancel(CancelledBy cancelledBy, LocalDateTime lessonStart, Instant now) {
		if (cancelledBy == CancelledBy.TEACHER) {
			return false;
		}
		return !isBeforeDeadline(lessonStart, now);
	}

	/** [start, end]가 [windowStart, windowEnd] 안에 있는가. 양 끝 포함. */
	private static boolean fitsIn(LocalTime start, LocalTime end, LocalTime windowStart, LocalTime windowEnd) {
		return !start.isBefore(windowStart) && !end.isAfter(windowEnd);
	}

}
