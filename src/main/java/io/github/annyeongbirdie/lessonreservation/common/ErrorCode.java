package io.github.annyeongbirdie.lessonreservation.common;

import org.springframework.http.HttpStatus;

/** API 오류 코드. 400 = 요청 값이 잘못됨, 404 = 대상 없음, 409 = 값은 맞지만 지금 상태와 충돌. */
public enum ErrorCode {

	INVALID_REQUEST(HttpStatus.BAD_REQUEST, "요청 형식이 올바르지 않습니다. 시각은 시간대를 포함해야 합니다 (예: 2026-12-02T09:00:00+09:00)."),
	INVALID_START_TIME(HttpStatus.BAD_REQUEST, "시작 시각은 10분 단위여야 합니다."),
	NOT_A_WEEKDAY(HttpStatus.BAD_REQUEST, "평일(월–금)에만 예약할 수 있습니다."),
	OUTSIDE_BOOKING_HOURS(HttpStatus.BAD_REQUEST, "예약 가능 시간(09:00–13:00, 21:00–23:00, 한국 시간) 안에서 끝나야 합니다."),
	PAST_DEADLINE(HttpStatus.BAD_REQUEST, "예약 마감(수업 전날 18:00, 한국 시간)이 지났습니다."),
	STUDENT_NOT_FOUND(HttpStatus.NOT_FOUND, "학생을 찾을 수 없습니다."),
	ENROLLMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "수강 등록을 찾을 수 없습니다."),
	LESSON_NOT_FOUND(HttpStatus.NOT_FOUND, "수업을 찾을 수 없습니다."),
	LESSON_OVERLAP(HttpStatus.CONFLICT, "다른 수업과 시간이 겹치거나 수업 사이 10분 간격이 부족합니다."),
	NO_LESSONS_LEFT(HttpStatus.CONFLICT, "이 수강 등록의 회차를 모두 사용했습니다."),
	LESSON_NOT_BOOKED(HttpStatus.CONFLICT, "예약 상태인 수업만 처리할 수 있습니다."),
	LESSON_ALREADY_STARTED(HttpStatus.CONFLICT, "이미 시작한 수업은 취소하거나 일정을 바꿀 수 없습니다."),
	LESSON_NOT_STARTED(HttpStatus.CONFLICT, "아직 시작하지 않은 수업은 완료나 무단 결석으로 표시할 수 없습니다."),
	RESCHEDULE_DEADLINE_PASSED(HttpStatus.CONFLICT, "원래 수업의 마감(전날 18:00, 한국 시간)이 지나 일정을 바꿀 수 없습니다. 취소로 처리해 주세요."),
	TIME_UNAVAILABLE(HttpStatus.CONFLICT, "예약할 수 없는 시간입니다."),
	INVALID_BLOCK_PERIOD(HttpStatus.BAD_REQUEST, "차단 시간은 10분 단위이고, 시작이 끝보다 앞서야 합니다."),
	BLOCK_REASON_REQUIRED(HttpStatus.BAD_REQUEST, "겹치는 수업을 취소하려면 학생에게 보일 취소 사유가 필요합니다."),
	BLOCK_CONFLICTS_WITH_LESSONS(HttpStatus.CONFLICT, "이 시간에 예약된 수업이 있습니다. 먼저 처리하거나, 강사 사정 취소 옵션(cancelConflictingLessons)을 쓰세요."),
	BLOCK_NOT_FOUND(HttpStatus.NOT_FOUND, "차단 시간을 찾을 수 없습니다."),
	NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 주소를 찾을 수 없습니다."),
	METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "이 주소에서 지원하지 않는 HTTP 메서드입니다.");

	private final HttpStatus status;
	private final String message;

	ErrorCode(HttpStatus status, String message) {
		this.status = status;
		this.message = message;
	}

	public HttpStatus status() {
		return status;
	}

	public String message() {
		return message;
	}

}
