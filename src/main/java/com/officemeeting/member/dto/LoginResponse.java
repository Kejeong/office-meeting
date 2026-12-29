package com.officemeeting.member.dto;

import java.time.Instant;

public record LoginResponse(String accessToken, Instant expiresAt) {

	/** 로그에 토큰이 남지 않게 한다. */
	@Override
	public String toString() {
		return "LoginResponse[expiresAt=" + expiresAt + "]";
	}

}
