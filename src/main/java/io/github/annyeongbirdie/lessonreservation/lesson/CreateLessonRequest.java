package io.github.annyeongbirdie.lessonreservation.lesson;

import java.time.OffsetDateTime;

import jakarta.validation.constraints.NotNull;

/**
 * 예약 요청. startAt은 시간대를 포함해야 한다 (예: 2026-12-02T09:00:00+09:00).
 * 해외에 있는 학생이 다른 시간대로 보내도 서울 시간으로 바꿔서 판단한다.
 */
public record CreateLessonRequest(
		@NotNull Long enrollmentId,
		@NotNull OffsetDateTime startAt) {
}
