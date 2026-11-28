package io.github.annyeongbirdie.lessonreservation.common;

import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** 예외를 한 가지 오류 응답 형식으로 바꾼다. 컨트롤러마다 try-catch를 쓰지 않아도 된다. */
@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(ApiException.class)
	public ResponseEntity<ErrorResponse> handleApiException(ApiException e) {
		ErrorCode code = e.getErrorCode();
		return ResponseEntity.status(code.status()).body(ErrorResponse.of(code, e.getDetails()));
	}

	/** JSON 형식 오류, 시간대 없는 시각 등 읽을 수 없는 요청 */
	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ErrorResponse> handleNotReadable(HttpMessageNotReadableException e) {
		return ResponseEntity.badRequest().body(ErrorResponse.of(ErrorCode.INVALID_REQUEST));
	}

	/** @NotNull 등 값 검사 실패 */
	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ErrorResponse> handleInvalid(MethodArgumentNotValidException e) {
		return ResponseEntity.badRequest().body(ErrorResponse.of(ErrorCode.INVALID_REQUEST));
	}

	/** 주소의 값이 빠졌거나 형식이 틀림 (예: ?date=2026-13-01, ?lessonType=PIANO) */
	@ExceptionHandler({ MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class })
	public ResponseEntity<ErrorResponse> handleBadParameter(Exception e) {
		return ResponseEntity.badRequest().body(ErrorResponse.of(ErrorCode.INVALID_REQUEST));
	}

}
