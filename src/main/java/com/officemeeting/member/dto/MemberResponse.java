package com.officemeeting.member.dto;

import com.officemeeting.member.entity.Member;
import com.officemeeting.member.entity.MemberRole;
import com.officemeeting.member.entity.MemberStatus;

public record MemberResponse(Long id, String email, String name, MemberRole role, MemberStatus status) {

	public static MemberResponse from(Member member) {
		return new MemberResponse(member.getId(), member.getEmail(), member.getName(), member.getRole(),
				member.getStatus());
	}

}
