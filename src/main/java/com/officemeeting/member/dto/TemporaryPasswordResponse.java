package com.officemeeting.member.dto;

public record TemporaryPasswordResponse(String temporaryPassword) {

	@Override
	public String toString() {
		return "TemporaryPasswordResponse[]";
	}

}
