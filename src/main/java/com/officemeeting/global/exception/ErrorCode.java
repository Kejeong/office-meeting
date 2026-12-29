package com.officemeeting.global.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;

/** 오류의 종류. 이름이 응답의 code로 나가고 프론트가 이 값으로 구분하므로, 한번 쓴 이름은 바꾸지 않는다. */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {
	// 공통
	INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값을 확인해 주세요."),
	INVALID_REQUEST(HttpStatus.BAD_REQUEST, "요청 형식이 맞지 않습니다."),
	LOGIN_REQUIRED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
	ACCESS_DENIED(HttpStatus.FORBIDDEN, "이 기능을 쓸 권한이 없습니다."),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버에 문제가 생겼습니다. 잠시 후 다시 시도해 주세요."),

	// 가입과 로그인
	NOT_COMPANY_EMAIL(HttpStatus.BAD_REQUEST, "회사 이메일로만 가입할 수 있습니다."),
	PASSWORD_TOO_LONG(HttpStatus.BAD_REQUEST, "비밀번호가 너무 깁니다. 영문 72자, 한글 24자까지 쓸 수 있습니다."),
	DUPLICATE_EMAIL(HttpStatus.CONFLICT, "이미 가입했거나 승인을 기다리는 이메일입니다."),
	LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 맞지 않습니다."),
	MEMBER_PENDING(HttpStatus.FORBIDDEN, "가입 승인 대기 중입니다. 관리자가 승인하면 로그인할 수 있습니다."),
	MEMBER_REJECTED(HttpStatus.FORBIDDEN, "가입이 거절되었습니다. 같은 이메일로 다시 가입할 수 있습니다."),
	MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "구성원을 찾을 수 없습니다."),
	ALREADY_PROCESSED(HttpStatus.CONFLICT, "이미 처리한 가입입니다."),

	// 장소
	PLACE_NOT_FOUND(HttpStatus.NOT_FOUND, "장소를 찾을 수 없습니다.");

	private final HttpStatus status;
	private final String message;

}
