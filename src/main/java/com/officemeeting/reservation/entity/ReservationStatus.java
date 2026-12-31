package com.officemeeting.reservation.entity;

public enum ReservationStatus {
	PENDING,  // 승인대기
	CONFIRMED,  // 확정
	REJECTED,  // 거절
	AUTO_CANCELLED,  // 자동취소
	CANCELLED,  // 본인취소
	CANCELLED_BY_ADMIN  // 관리자취소
}
