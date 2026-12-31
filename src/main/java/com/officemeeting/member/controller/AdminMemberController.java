package com.officemeeting.member.controller;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.officemeeting.member.dto.MemberResponse;
import com.officemeeting.member.dto.TemporaryPasswordResponse;
import com.officemeeting.member.entity.MemberStatus;
import com.officemeeting.member.service.MemberService;

@Tag(name = "관리자: 구성원 관리", description = "관리자만 사용 가능하다.")
@RestController
@RequestMapping("/api/admin/members")
@RequiredArgsConstructor
public class AdminMemberController {

	private final MemberService memberService;

	@Operation(summary = "상태별 구성원 목록", description = "먼저 가입한 순서로 보여준다. 가입 대기 목록은 PENDING으로 조회한다.")
	@GetMapping
	public List<MemberResponse> findByStatus(@RequestParam MemberStatus status) {
		return memberService.findByStatus(status);
	}

	@Operation(summary = "가입 승인")
	@ApiResponse(responseCode = "404", description = "MEMBER_NOT_FOUND: 없는 구성원")
	@ApiResponse(responseCode = "409", description = "ALREADY_PROCESSED: 이미 처리한 가입")
	@PostMapping("/{id}/approve")
	public MemberResponse approve(@PathVariable Long id) {
		return memberService.approve(id);
	}

	@Operation(summary = "가입 거절")
	@ApiResponse(responseCode = "404", description = "MEMBER_NOT_FOUND: 없는 구성원")
	@ApiResponse(responseCode = "409", description = "ALREADY_PROCESSED: 이미 처리한 가입")
	@PostMapping("/{id}/reject")
	public MemberResponse reject(@PathVariable Long id) {
		return memberService.reject(id);
	}

	@Operation(summary = "관리자 지정", description = "승인된 구성원만 지정할 수 있다. 지정할 사람은 APPROVED 목록에서 고른다.")
	@ApiResponse(responseCode = "404", description = "MEMBER_NOT_FOUND: 없는 구성원")
	@ApiResponse(responseCode = "409", description = "MEMBER_NOT_APPROVED: 승인된 구성원이 아님")
	@PostMapping("/{id}/grant-admin")
	public MemberResponse grantAdmin(@PathVariable Long id) {
		return memberService.grantAdmin(id);
	}

	@Operation(summary = "관리자 해제", description = "마지막 관리자는 해제할 수 없다.")
	@ApiResponse(responseCode = "404", description = "MEMBER_NOT_FOUND: 없는 구성원")
	@ApiResponse(responseCode = "409", description = "LAST_ADMIN: 마지막 관리자")
	@PostMapping("/{id}/revoke-admin")
	public MemberResponse revokeAdmin(@PathVariable Long id) {
		return memberService.revokeAdmin(id);
	}

	@Operation(summary = "계정 비활성화", description = "로그인을 막고, 아직 시작하지 않은 예약과 신청을 자동 취소한다. 되돌릴 수 없다.")
	@ApiResponse(responseCode = "404", description = "MEMBER_NOT_FOUND: 없는 구성원")
	@ApiResponse(responseCode = "409", description = "LAST_ADMIN: 마지막 관리자, MEMBER_NOT_APPROVED: 승인된 구성원이 아님")
	@PostMapping("/{id}/deactivate")
	public MemberResponse deactivate(@PathVariable Long id) {
		return memberService.deactivate(id);
	}

	@Operation(summary = "임시 비밀번호 발급", description = "이전 비밀번호는 바로 쓸 수 없게 된다. 임시 비밀번호는 이 응답에서만 볼 수 있으니 본인에게 전달한다. 이미 로그인한 토큰은 만료될 때까지(최대 8시간) 쓸 수 있다.")
	@ApiResponse(responseCode = "404", description = "MEMBER_NOT_FOUND: 없는 구성원")
	@ApiResponse(responseCode = "409", description = "MEMBER_NOT_APPROVED: 승인된 구성원이 아님")
	@PostMapping("/{id}/temporary-password")
	public TemporaryPasswordResponse issueTemporaryPassword(@PathVariable Long id) {
		return memberService.issueTemporaryPassword(id);
	}

}
