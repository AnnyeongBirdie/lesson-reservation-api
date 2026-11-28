package io.github.annyeongbirdie.lessonreservation.lesson;

import java.time.OffsetDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;

public record LessonHistoryResponse(
		LessonAction action,
		String beforeValue,
		String afterValue,
		String memo,
		@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ssXXX", timezone = "Asia/Seoul") OffsetDateTime createdAt) {

	public static LessonHistoryResponse from(LessonHistory history) {
		return new LessonHistoryResponse(
				history.getAction(),
				history.getBeforeValue(),
				history.getAfterValue(),
				history.getMemo(),
				LessonResponse.toSeoul(history.getCreatedAt()));
	}

}
