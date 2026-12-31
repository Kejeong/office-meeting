package com.officemeeting.member.entity;

import java.time.Instant;
import java.util.Locale;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import com.officemeeting.global.exception.BusinessException;
import com.officemeeting.global.exception.ErrorCode;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private String email;

	private String passwordHash;

	private String name;

	@Enumerated(EnumType.STRING)
	private MemberRole role;

	@Enumerated(EnumType.STRING)
	private MemberStatus status;

	private Instant createdAt;

	private Member(String email, String passwordHash, String name, MemberRole role, MemberStatus status) {
		this.email = email;
		this.passwordHash = passwordHash;
		this.name = name;
		this.role = role;
		this.status = status;
		this.createdAt = Instant.now();
	}

	/** 관리자의 승인을 기다리는 구성원 */
	public static Member signUp(String email, String passwordHash, String name) {
		return new Member(email, passwordHash, name, MemberRole.MEMBER, MemberStatus.PENDING);
	}

	/** 서버 설정으로 만드는 첫 관리자 */
	public static Member firstAdmin(String email, String passwordHash) {
		return new Member(email, passwordHash, "관리자", MemberRole.ADMIN, MemberStatus.APPROVED);
	}

	/** 거절된 뒤 같은 이메일로 다시 가입한다. */
	public void signUpAgain(String passwordHash, String name) {
		if (status != MemberStatus.REJECTED) {
			throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
		}
		this.passwordHash = passwordHash;
		this.name = name;
		this.status = MemberStatus.PENDING;
	}

	public void approve() {
		requirePending();
		status = MemberStatus.APPROVED;
	}

	public void reject() {
		requirePending();
		status = MemberStatus.REJECTED;
	}

	public void grantAdmin() {
		requireApproved();
		role = MemberRole.ADMIN;
	}

	public void revokeAdmin() {
		role = MemberRole.MEMBER;
	}

	public void deactivate() {
		requireApproved();
		status = MemberStatus.DEACTIVATED;
	}

	public void issueTemporaryPassword(String passwordHash) {
		requireApproved();
		this.passwordHash = passwordHash;
	}

	public void changePassword(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	private void requireApproved() {
		if (status != MemberStatus.APPROVED) {
			throw new BusinessException(ErrorCode.MEMBER_NOT_APPROVED);
		}
	}

	private void requirePending() {
		if (status != MemberStatus.PENDING) {
			throw new BusinessException(ErrorCode.ALREADY_PROCESSED);
		}
	}

	/** 대소문자만 다른 이메일을 같은 계정으로 다루기 위해 소문자로 저장하고 찾는다. */
	public static String normalizeEmail(String email) {
		return email.toLowerCase(Locale.ROOT);
	}

}
