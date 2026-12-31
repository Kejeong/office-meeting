package com.officemeeting.member.service;

import java.time.Duration;
import java.time.Instant;

import lombok.RequiredArgsConstructor;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.officemeeting.global.exception.BusinessException;
import com.officemeeting.global.exception.ErrorCode;
import com.officemeeting.member.dto.LoginRequest;
import com.officemeeting.member.dto.LoginResponse;
import com.officemeeting.member.entity.Member;
import com.officemeeting.member.repository.MemberRepository;

@Service
@RequiredArgsConstructor
public class AuthService {

	private static final Duration TOKEN_VALIDITY = Duration.ofHours(8);

	private final MemberRepository memberRepository;

	private final PasswordEncoder passwordEncoder;

	private final JwtEncoder jwtEncoder;

	@Transactional(readOnly = true)
	public LoginResponse login(LoginRequest request) {
		Member member = memberRepository.findByEmail(Member.normalizeEmail(request.email()))
			.filter(found -> passwordEncoder.matches(request.password(), found.getPasswordHash()))
			.orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_FAILED));

		switch (member.getStatus()) {
			case PENDING -> throw new BusinessException(ErrorCode.MEMBER_PENDING);
			case REJECTED -> throw new BusinessException(ErrorCode.MEMBER_REJECTED);
			case DEACTIVATED -> throw new BusinessException(ErrorCode.MEMBER_DEACTIVATED);
			case APPROVED -> {
			}
		}
		return issueToken(member);
	}

	/** 권한은 토큰에 넣지 않는다. 요청마다 DB에서 확인해야 바뀐 권한이 바로 반영된다. */
	private LoginResponse issueToken(Member member) {
		Instant now = Instant.now();
		Instant expiresAt = now.plus(TOKEN_VALIDITY);
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.subject(member.getId().toString())
			.issuedAt(now)
			.expiresAt(expiresAt)
			.build();
		return new LoginResponse(jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue(), expiresAt);
	}

}
