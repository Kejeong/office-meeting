package com.officemeeting.member.service;

import lombok.RequiredArgsConstructor;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** 가입 승인은 관리자만 할 수 있으므로, 관리자가 한 명도 없으면 서버가 켜질 때 첫 관리자를 만든다. */
@Component
@RequiredArgsConstructor
public class FirstAdminInitializer implements ApplicationRunner {

	private final MemberService memberService;

	private final FirstAdminProperties properties;

	@Override
	public void run(ApplicationArguments arguments) {
		memberService.createFirstAdminIfNone(properties.email(), properties.password());
	}

}
