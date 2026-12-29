package com.officemeeting.member.service;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.first-admin")
public record FirstAdminProperties(
		@NotBlank(message = "ADMIN_EMAIL을 적어 주세요.") @Email(message = "ADMIN_EMAIL이 이메일 형식이 아닙니다.") String email,
		@Size(min = 8, message = "ADMIN_PASSWORD는 8자 이상이어야 합니다.") String password) {

	/** 로그에 비밀번호가 남지 않게 한다. */
	@Override
	public String toString() {
		return "FirstAdminProperties[email=" + email + "]";
	}

}
