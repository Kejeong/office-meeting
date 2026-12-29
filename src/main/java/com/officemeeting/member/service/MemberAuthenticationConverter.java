package com.officemeeting.member.service;

import lombok.RequiredArgsConstructor;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.officemeeting.member.entity.Member;
import com.officemeeting.member.entity.MemberStatus;
import com.officemeeting.member.repository.MemberRepository;

/** 요청마다 DB에서 계정 상태와 권한을 확인한다. 토큰이 남아 있어도 쓸 수 없는 계정이면 막는다. */
@Component
@RequiredArgsConstructor
public class MemberAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

	private final MemberRepository memberRepository;

	@Override
	@Transactional(readOnly = true)
	public AbstractAuthenticationToken convert(Jwt jwt) {
		Member member = memberRepository.findById(Long.valueOf(jwt.getSubject()))
			.filter(found -> found.getStatus() == MemberStatus.APPROVED)
			.orElseThrow(() -> new InvalidBearerTokenException("사용할 수 없는 계정입니다."));
		return new JwtAuthenticationToken(jwt, AuthorityUtils.createAuthorityList("ROLE_" + member.getRole()));
	}
}
