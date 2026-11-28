package io.github.annyeongbirdie.lessonreservation.block;

import java.time.OffsetDateTime;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 차단 요청.
 * - memo: 마리만 보는 메모 (예: "영화")
 * - cancelConflictingLessons: false(기본) → 겹치는 수업이 있으면 거절하고 목록을 돌려준다 (가)
 *                             true → 차단을 만들고 겹치는 수업을 강사 사정으로 취소한다 (나)
 * - reason: (나)에서 취소된 수업에 남길 사유. 학생에게 보일 수 있으니 개인 사정을 적지 않는다.
 */
public record CreateBlockRequest(
		@NotNull OffsetDateTime startAt,
		@NotNull OffsetDateTime endAt,
		@Size(max = 255) String memo,
		boolean cancelConflictingLessons,
		@Size(max = 255) String reason) {
}
