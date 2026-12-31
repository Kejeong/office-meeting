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
	ALREADY_PROCESSED(HttpStatus.CONFLICT, "이미 처리한 신청입니다."),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버에 문제가 생겼습니다. 잠시 후 다시 시도해 주세요."),

	// 가입과 로그인
	NOT_COMPANY_EMAIL(HttpStatus.BAD_REQUEST, "회사 이메일로만 가입할 수 있습니다."),
	PASSWORD_TOO_LONG(HttpStatus.BAD_REQUEST, "비밀번호가 너무 깁니다. 영문 72자, 한글 24자까지 쓸 수 있습니다."),
	WRONG_PASSWORD(HttpStatus.BAD_REQUEST, "현재 비밀번호가 맞지 않습니다."),
	DUPLICATE_EMAIL(HttpStatus.CONFLICT, "이미 가입했거나 승인을 기다리는 이메일입니다."),
	LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 맞지 않습니다."),
	MEMBER_PENDING(HttpStatus.FORBIDDEN, "가입 승인 대기 중입니다. 관리자가 승인하면 로그인할 수 있습니다."),
	MEMBER_REJECTED(HttpStatus.FORBIDDEN, "가입이 거절되었습니다. 같은 이메일로 다시 가입할 수 있습니다."),
	MEMBER_DEACTIVATED(HttpStatus.FORBIDDEN, "비활성화된 계정입니다. 관리자에게 문의해 주세요."),
	MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "구성원을 찾을 수 없습니다."),
	MEMBER_NOT_APPROVED(HttpStatus.CONFLICT, "승인된 구성원이 아닙니다."),
	LAST_ADMIN(HttpStatus.CONFLICT, "마지막 관리자입니다. 다른 관리자를 먼저 지정해 주세요."),

	// 장소
	PLACE_NOT_FOUND(HttpStatus.NOT_FOUND, "장소를 찾을 수 없습니다."),

	// 예약
	INVALID_TIME_RANGE(HttpStatus.BAD_REQUEST, "종료 시각은 시작 시각보다 늦어야 합니다."),
	PAST_TIME(HttpStatus.BAD_REQUEST, "지난 시간은 예약할 수 없습니다."),
	OUTSIDE_OPERATING_HOURS(HttpStatus.BAD_REQUEST, "장소의 운영 시간 안에서만 예약할 수 있습니다."),
	BOOKING_TOO_LONG(HttpStatus.BAD_REQUEST, "한 번에 예약할 수 있는 시간을 넘었습니다."),
	PLACE_UNDER_MAINTENANCE(HttpStatus.CONFLICT, "점검 중이라 예약할 수 없는 장소입니다."),
	TIME_ALREADY_BOOKED(HttpStatus.CONFLICT, "이미 예약된 시간입니다."),
	RESERVATION_NOT_FOUND(HttpStatus.NOT_FOUND, "예약을 찾을 수 없습니다."),
	RESERVATION_ALREADY_STARTED(HttpStatus.CONFLICT, "이미 시작한 예약은 바꿀 수 없습니다."),
	RESERVATION_ALREADY_ENDED(HttpStatus.CONFLICT, "이미 끝난 예약은 취소할 수 없습니다."),
	RESERVATION_CLOSED(HttpStatus.CONFLICT, "이미 거절되거나 취소된 예약입니다."),
	RESERVATION_NOT_CONFIRMED(HttpStatus.CONFLICT, "확정된 예약만 취소할 수 있습니다.");

	private final HttpStatus status;
	private final String message;

}
