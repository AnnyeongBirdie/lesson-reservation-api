package io.github.annyeongbirdie.lessonreservation.common;

/** 규칙 위반을 알리는 예외. 오류 코드 하나와, 필요하면 추가 정보(details)를 들고 다닌다. */
public class ApiException extends RuntimeException {

	private final ErrorCode errorCode;
	private final Object details;

	public ApiException(ErrorCode errorCode) {
		this(errorCode, null);
	}

	public ApiException(ErrorCode errorCode, Object details) {
		super(errorCode.message());
		this.errorCode = errorCode;
		this.details = details;
	}

	public ErrorCode getErrorCode() {
		return errorCode;
	}

	public Object getDetails() {
		return details;
	}

}
