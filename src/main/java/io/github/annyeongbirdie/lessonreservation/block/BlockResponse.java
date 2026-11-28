package io.github.annyeongbirdie.lessonreservation.block;

import java.time.OffsetDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;

import io.github.annyeongbirdie.lessonreservation.lesson.LessonResponse;

/** 관리자용 응답 (메모 포함). cancelledLessons는 (나)로 취소된 수업 목록 → 마리가 학생에게 직접 연락할 때 쓴다. */
public record BlockResponse(
		Long id,
		@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ssXXX", timezone = "Asia/Seoul") OffsetDateTime startAt,
		@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ssXXX", timezone = "Asia/Seoul") OffsetDateTime endAt,
		String memo,
		List<LessonResponse> cancelledLessons) {

	public static BlockResponse from(BlockedPeriod block, List<LessonResponse> cancelledLessons) {
		return new BlockResponse(block.getId(),
				LessonResponse.toSeoul(block.getStartAt()),
				LessonResponse.toSeoul(block.getEndAt()),
				block.getMemo(),
				cancelledLessons);
	}

}
