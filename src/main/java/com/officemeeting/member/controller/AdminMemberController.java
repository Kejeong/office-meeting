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
import com.officemeeting.member.entity.MemberStatus;
import com.officemeeting.member.service.MemberService;

@Tag(name = "관리자: 가입 처리", description = "관리자만 쓸 수 있다.")
@ApiResponse(responseCode = "400", description = "INVALID_REQUEST: 요청 값이 맞지 않음")
@ApiResponse(responseCode = "401", description = "LOGIN_REQUIRED: 토큰이 없거나 만료됨")
@ApiResponse(responseCode = "403", description = "ACCESS_DENIED: 관리자가 아님")
@RestController
@RequestMapping("/api/admin/members")
@RequiredArgsConstructor
public class AdminMemberController {

	private final MemberService memberService;

	@Operation(summary = "상태별 구성원 목록", description = "먼저 가입한 순서로 보여준다. 가입 대기 목록은 PENDING으로 조회한다.")
	@ApiResponse(responseCode = "200", description = "구성원 목록")
	@GetMapping
	public List<MemberResponse> findByStatus(@RequestParam MemberStatus status) {
		return memberService.findByStatus(status);
	}

	@Operation(summary = "가입 승인")
	@ApiResponse(responseCode = "200", description = "승인됨")
	@ApiResponse(responseCode = "404", description = "MEMBER_NOT_FOUND: 없는 구성원")
	@ApiResponse(responseCode = "409", description = "ALREADY_PROCESSED: 이미 처리한 가입")
	@PostMapping("/{id}/approve")
	public MemberResponse approve(@PathVariable Long id) {
		return memberService.approve(id);
	}

	@Operation(summary = "가입 거절")
	@ApiResponse(responseCode = "200", description = "거절됨")
	@ApiResponse(responseCode = "404", description = "MEMBER_NOT_FOUND: 없는 구성원")
	@ApiResponse(responseCode = "409", description = "ALREADY_PROCESSED: 이미 처리한 가입")
	@PostMapping("/{id}/reject")
	public MemberResponse reject(@PathVariable Long id) {
		return memberService.reject(id);
	}

}
