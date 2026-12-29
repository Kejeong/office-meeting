package com.officemeeting.member.entity;

public enum MemberStatus {
	/** 가입 승인 대기 */
	PENDING,
	/** 승인되어 사용할 수 있음 */
	APPROVED,
	/** 가입 거절. 같은 이메일로 다시 가입할 수 있다 */
	REJECTED
}
