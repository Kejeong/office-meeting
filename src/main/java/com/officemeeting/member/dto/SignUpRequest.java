package com.officemeeting.member.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SignUpRequest(
		@NotBlank(message = "이메일을 입력해 주세요.")
		@Email(message = "이메일 형식이 아닙니다.")
		@Size(max = 254, message = "이메일은 254자까지 입력할 수 있습니다.")
		String email,

		@NotNull(message = "비밀번호를 입력해 주세요.")
		@Size(min = 8, message = "비밀번호는 8자 이상이어야 합니다.")
		String password,

		@NotBlank(message = "이름을 입력해 주세요.")
		@Size(max = 50, message = "이름은 50자까지 입력할 수 있습니다.")
		String name) {

	/** 로그에 비밀번호가 남지 않게 한다. */
	@Override
	public String toString() {
		return "SignUpRequest[email=" + email + ", name=" + name + "]";
	}

}
