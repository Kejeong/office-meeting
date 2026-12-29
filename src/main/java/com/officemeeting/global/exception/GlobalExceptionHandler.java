package com.officemeeting.global.exception;

import java.util.LinkedHashMap;
import java.util.Map;

import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** 모든 오류를 같은 형식(ProblemDetail)으로 응답하고, code로 오류의 종류를 알려준다. */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	private static final String CODE = "code";

	/** DB 제약 이름(db/migration)과 그 제약을 어겼을 때의 오류 */
	private static final Map<String, ErrorCode> CONSTRAINT_ERRORS = Map.of("uk_member_email",
			ErrorCode.DUPLICATE_EMAIL);

	@ExceptionHandler
	ProblemDetail handleBusiness(BusinessException exception) {
		return problem(exception.getErrorCode(), exception.getMessage());
	}

	@ExceptionHandler
	ProblemDetail handleAuthentication(AuthenticationException exception) {
		return problem(ErrorCode.LOGIN_REQUIRED);
	}

	@ExceptionHandler
	ProblemDetail handleAccessDenied(AccessDeniedException exception) {
		return problem(ErrorCode.ACCESS_DENIED);
	}

	/** 동시에 들어온 요청은 미리 확인해도 겹칠 수 있어 DB 제약이 막는다. 모르는 제약이면 서버 오류로 다룬다. */
	@ExceptionHandler
	ProblemDetail handleDataIntegrity(DataIntegrityViolationException exception) {
		if (exception.getCause() instanceof ConstraintViolationException violation
				&& violation.getConstraintName() != null
				&& CONSTRAINT_ERRORS.containsKey(violation.getConstraintName())) {
			return problem(CONSTRAINT_ERRORS.get(violation.getConstraintName()));
		}
		return handleUnexpected(exception);
	}

	@ExceptionHandler
	ProblemDetail handleUnexpected(Exception exception) {
		log.error("처리하지 못한 오류", exception);
		return problem(ErrorCode.INTERNAL_ERROR);
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		Map<String, String> errors = new LinkedHashMap<>();
		exception.getBindingResult().getFieldErrors()
			.forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));

		ProblemDetail body = problem(ErrorCode.INVALID_INPUT);
		body.setProperty("errors", errors);
		return handleExceptionInternal(exception, body, headers, status, request);
	}

	/** 요청 형식 오류처럼 Spring이 직접 만드는 응답에도 code와 우리 문구를 넣는다. */
	@Override
	protected ResponseEntity<Object> createResponseEntity(Object body, HttpHeaders headers, HttpStatusCode status,
			WebRequest request) {
		if (body instanceof ProblemDetail problem
				&& (problem.getProperties() == null || !problem.getProperties().containsKey(CODE))) {
			ErrorCode errorCode = status.is5xxServerError() ? ErrorCode.INTERNAL_ERROR : ErrorCode.INVALID_REQUEST;
			problem.setProperty(CODE, errorCode);
			problem.setDetail(errorCode.getMessage());
		}
		return super.createResponseEntity(body, headers, status, request);
	}

	private static ProblemDetail problem(ErrorCode errorCode) {
		return problem(errorCode, errorCode.getMessage());
	}

	private static ProblemDetail problem(ErrorCode errorCode, String detail) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(errorCode.getStatus(), detail);
		problem.setProperty(CODE, errorCode);
		return problem;
	}

}
