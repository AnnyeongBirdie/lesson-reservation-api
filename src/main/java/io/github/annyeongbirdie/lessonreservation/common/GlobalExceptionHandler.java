package io.github.annyeongbirdie.lessonreservation.common;

import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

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

	/** 없는 주소. Spring은 어떤 컨트롤러에도 맞지 않는 요청을 "없는 파일"로 보고 이 예외를 던진다. */
	@ExceptionHandler(NoResourceFoundException.class)
	public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException e) {
		return ResponseEntity.status(ErrorCode.NOT_FOUND.status())
				.body(ErrorResponse.of(ErrorCode.NOT_FOUND));
	}

	/** 주소는 있지만 메서드가 다름. 405에는 받을 수 있는 메서드를 Allow 헤더로 알려야 한다 (RFC 9110). */
	@ExceptionHandler(HttpRequestMethodNotSupportedException.class)
	public ResponseEntity<ErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
		return ResponseEntity.status(ErrorCode.METHOD_NOT_ALLOWED.status())
				.headers(e.getHeaders()) // 예외가 이미 만들어 둔 Allow 헤더를 그대로 붙인다
				.body(ErrorResponse.of(ErrorCode.METHOD_NOT_ALLOWED));
	}

}
