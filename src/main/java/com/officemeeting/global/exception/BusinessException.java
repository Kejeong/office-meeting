package com.officemeeting.global.exception;

import lombok.Getter;

/** 요청이 업무 규칙에 맞지 않을 때 던진다. 응답은 GlobalExceptionHandler가 만든다. */
@Getter
public class BusinessException extends RuntimeException {

	private final ErrorCode errorCode;

	public BusinessException(ErrorCode errorCode) {
		this(errorCode, errorCode.getMessage());
	}

	/** 메시지에 설정값처럼 실행할 때 정해지는 내용이 들어갈 때 쓴다. */
	public BusinessException(ErrorCode errorCode, String message) {
		super(message);
		this.errorCode = errorCode;
	}

}
