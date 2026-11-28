package io.github.annyeongbirdie.lessonreservation.slot;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.annyeongbirdie.lessonreservation.lesson.LessonType;

/** 빈 시간 계산 (DB 없음). "지금" = 2026-12-01(화) 10:00 서울. 대상 날짜 = 12/3(목). */
class SlotPolicyTest {

	private static final Instant NOW = Instant.parse("2026-12-01T01:00:00Z");
	private static final LocalDate THU = LocalDate.of(2026, 12, 3);

	private static LocalDateTime thu(int hour, int minute) {
		return THU.atTime(hour, minute);
	}

	@Test
	@DisplayName("빈 날 45분 수업: 아침 09:00–12:10 20개 + 저녁 21:00–22:10 8개 = 28개")
	void emptyDay_video45() {
		List<LocalDateTime> starts = SlotPolicy.availableStarts(THU, LessonType.VIDEO_45, NOW, List.of(), List.of());

		assertThat(starts).hasSize(28);
		assertThat(starts.get(0)).isEqualTo(thu(9, 0));
		assertThat(starts).contains(thu(12, 10)).doesNotContain(thu(12, 20));
		assertThat(starts.get(starts.size() - 1)).isEqualTo(thu(22, 10));
	}

	@Test
	@DisplayName("주말은 빈 목록")
	void weekend_empty() {
		assertThat(SlotPolicy.availableStarts(LocalDate.of(2026, 12, 5), LessonType.PHONE_20, NOW, List.of(), List.of()))
				.isEmpty();
	}

	@Test
	@DisplayName("마감이 지난 날(오늘)은 빈 목록")
	void pastDeadline_empty() {
		assertThat(SlotPolicy.availableStarts(LocalDate.of(2026, 12, 1), LessonType.PHONE_20, NOW, List.of(), List.of()))
				.isEmpty();
	}

	@Test
	@DisplayName("10:00–10:45 수업이 있으면 09:10–10:50 시작은 빠지고 09:00, 11:00은 남는다 (buffer 10분)")
	void bookedLesson_excludesWithBuffer() {
		List<TimeRange> lessons = List.of(new TimeRange(thu(10, 0), thu(10, 45)));

		List<LocalDateTime> starts = SlotPolicy.availableStarts(THU, LessonType.VIDEO_45, NOW, lessons, List.of());

		assertThat(starts).contains(thu(9, 0), thu(11, 0))
				.doesNotContain(thu(9, 10), thu(10, 0), thu(10, 50));
	}

	@Test
	@DisplayName("09:00–11:30 차단이 있으면 09:00–11:20 시작은 빠지고 11:30은 남는다 (buffer 없음)")
	void block_excludesWithoutBuffer() {
		List<TimeRange> blocks = List.of(new TimeRange(thu(9, 0), thu(11, 30)));

		List<LocalDateTime> starts = SlotPolicy.availableStarts(THU, LessonType.VIDEO_45, NOW, List.of(), blocks);

		assertThat(starts).doesNotContain(thu(9, 0), thu(11, 20)).contains(thu(11, 30));
		assertThat(starts.get(0)).isEqualTo(thu(11, 30));
	}

}
