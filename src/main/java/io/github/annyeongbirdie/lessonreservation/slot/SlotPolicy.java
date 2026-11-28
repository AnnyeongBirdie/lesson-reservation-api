package io.github.annyeongbirdie.lessonreservation.slot;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import io.github.annyeongbirdie.lessonreservation.lesson.BookingTimePolicy;
import io.github.annyeongbirdie.lessonreservation.lesson.LessonType;
import io.github.annyeongbirdie.lessonreservation.lesson.OverlapPolicy;

/**
 * 빈 시간 계산. DB 없이 순수하게 판단한다.
 * 규칙을 새로 만들지 않고, 예약 검사가 쓰는 규칙(BookingTimePolicy, OverlapPolicy)을 그대로 쓴다.
 * → "목록에 있는 시각 = 실제로 예약되는 시각"이 되게 한다.
 */
public final class SlotPolicy {

	private static final int STEP_MINUTES = 10;

	private SlotPolicy() {
	}

	public static List<LocalDateTime> availableStarts(LocalDate date, LessonType type, Instant now,
			List<TimeRange> bookedLessons, List<TimeRange> blocks) {
		List<LocalDateTime> result = new ArrayList<>();
		if (!BookingTimePolicy.isWeekday(date)) {
			return result;
		}
		// 그날 00:00부터 10분씩 모든 후보를 만들고, 예약 규칙으로 걸러낸다 (하루 144개라 충분히 빠르다)
		for (LocalDateTime start = date.atStartOfDay(); start.toLocalDate().equals(date);
				start = start.plusMinutes(STEP_MINUTES)) {
			if (isAvailable(start, type, now, bookedLessons, blocks)) {
				result.add(start);
			}
		}
		return result;
	}

	private static boolean isAvailable(LocalDateTime start, LessonType type, Instant now,
			List<TimeRange> bookedLessons, List<TimeRange> blocks) {
		if (!BookingTimePolicy.fitsInBookingHours(start, type) || !BookingTimePolicy.isBeforeDeadline(start, now)) {
			return false;
		}
		LocalDateTime end = start.plus(type.duration());
		boolean lessonConflict = bookedLessons.stream()
				.anyMatch(other -> OverlapPolicy.conflictsWithLesson(start, end, other.start(), other.end()));
		boolean blockConflict = blocks.stream()
				.anyMatch(block -> OverlapPolicy.conflictsWithBlock(start, end, block.start(), block.end()));
		return !lessonConflict && !blockConflict;
	}

}
