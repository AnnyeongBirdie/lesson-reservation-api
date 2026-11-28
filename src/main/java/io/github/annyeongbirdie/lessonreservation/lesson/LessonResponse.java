package io.github.annyeongbirdie.lessonreservation.lesson;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * 수업 응답. 엔티티를 그대로 내보내지 않고 필요한 값만 옮긴다 (LAZY 연관 오류 방지, 내부 구조 숨김).
 * 시각은 항상 서울 시간(+09:00)으로, 초까지 써서 돌려준다.
 * (기본 형식은 초가 0이면 "09:00+09:00"처럼 초를 빼서 헷갈린다.)
 */
public record LessonResponse(
		Long id,
		Long enrollmentId,
		LessonType lessonType,
		@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ssXXX", timezone = "Asia/Seoul") OffsetDateTime startAt,
		@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ssXXX", timezone = "Asia/Seoul") OffsetDateTime endAt,
		LessonStatus status,
		boolean charged,
		CancelledBy cancelledBy,
		String cancelReason,
		@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ssXXX", timezone = "Asia/Seoul") OffsetDateTime cancelledAt) {

	public static LessonResponse from(Lesson lesson) {
		return new LessonResponse(
				lesson.getId(),
				lesson.getEnrollment().getId(),
				lesson.getEnrollment().getLessonType(),
				toSeoul(lesson.getStartAt()),
				toSeoul(lesson.getEndAt()),
				lesson.getStatus(),
				lesson.isCharged(),
				lesson.getCancelledBy(),
				lesson.getCancelReason(),
				toSeoul(lesson.getCancelledAt()));
	}

	/** 서울 시간(LocalDateTime) → +09:00이 붙은 OffsetDateTime. 다른 패키지(block)의 응답에서도 쓴다. */
	public static OffsetDateTime toSeoul(LocalDateTime seoulTime) {
		return seoulTime == null ? null : seoulTime.atZone(BookingTimePolicy.SEOUL).toOffsetDateTime();
	}

}
