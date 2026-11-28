package io.github.annyeongbirdie.lessonreservation.lesson;

import java.time.OffsetDateTime;

import jakarta.validation.constraints.NotNull;

/** 일시 변경 요청. 새 시작 시각은 시간대를 포함해야 한다. */
public record RescheduleLessonRequest(@NotNull OffsetDateTime startAt) {
}
