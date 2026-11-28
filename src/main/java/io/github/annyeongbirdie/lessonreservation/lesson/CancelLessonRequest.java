package io.github.annyeongbirdie.lessonreservation.lesson;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 취소 요청. 사유는 선택이지만 보강(지원 후 구현)을 받으려면 필요하다. */
public record CancelLessonRequest(
		@NotNull CancelledBy cancelledBy,
		@Size(max = 255) String reason) {
}
