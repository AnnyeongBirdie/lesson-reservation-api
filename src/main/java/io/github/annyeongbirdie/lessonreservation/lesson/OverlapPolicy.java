package io.github.annyeongbirdie.lessonreservation.lesson;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 겹침 규칙 한 곳. 예약·일시 변경 검사와 빈 시간 조회가 같은 식을 쓴다.
 * 구간은 [시작, 끝) 이고, 끝이 맞닿는 것은 겹침이 아니다.
 */
public final class OverlapPolicy {

	/** 수업과 수업 사이 간격 */
	public static final Duration LESSON_BUFFER = Duration.ofMinutes(10);

	private OverlapPolicy() {
	}

	/** 다른 수업과 겹치거나 10분 buffer를 침범하는가. (예: 09:00–09:45 뒤 09:50 시작 → true, 09:55 → false) */
	public static boolean conflictsWithLesson(LocalDateTime start, LocalDateTime end,
			LocalDateTime otherStart, LocalDateTime otherEnd) {
		return start.isBefore(otherEnd.plus(LESSON_BUFFER)) && otherStart.isBefore(end.plus(LESSON_BUFFER));
	}

	/** 예약 차단 시간과 겹치는가. buffer 없음 (이동 시간은 차단 시간 안에 넣는다). */
	public static boolean conflictsWithBlock(LocalDateTime start, LocalDateTime end,
			LocalDateTime blockStart, LocalDateTime blockEnd) {
		return start.isBefore(blockEnd) && blockStart.isBefore(end);
	}

}
