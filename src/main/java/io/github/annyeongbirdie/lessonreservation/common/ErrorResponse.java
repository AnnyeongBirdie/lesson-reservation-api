package io.github.annyeongbirdie.lessonreservation.common;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 모든 오류 응답의 형식: { "code": "...", "message": "..." }
 * details는 있을 때만 붙는다 (예: 차단하려는 시간과 겹치는 수업 목록).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(String code, String message, Object details) {

	public static ErrorResponse of(ErrorCode errorCode) {
		return of(errorCode, null);
	}

	public static ErrorResponse of(ErrorCode errorCode, Object details) {
		return new ErrorResponse(errorCode.name(), errorCode.message(), details);
	}

}
