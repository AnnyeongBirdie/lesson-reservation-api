package io.github.annyeongbirdie.lessonreservation.common;

/** 규칙 위반을 알리는 예외. 오류 코드 하나를 들고 다닌다. */
public class ApiException extends RuntimeException {

	private final ErrorCode errorCode;

	public ApiException(ErrorCode errorCode) {
		super(errorCode.message());
		this.errorCode = errorCode;
	}

	public ErrorCode getErrorCode() {
		return errorCode;
	}

}
