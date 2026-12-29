package com.officemeeting.member.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.officemeeting.member.dto.MemberResponse;
import com.officemeeting.member.dto.SignUpRequest;
import com.officemeeting.member.service.MemberService;

@Tag(name = "가입")
@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

	private final MemberService memberService;

	@Operation(summary = "가입 신청", description = "회사 이메일로 신청하고, 관리자가 승인하면 로그인할 수 있다. 거절된 이메일은 다시 신청할 수 있다.")
	@ApiResponse(responseCode = "201", description = "승인 대기 상태로 접수됨")
	@ApiResponse(responseCode = "400", description = "INVALID_INPUT: 입력값이 맞지 않음, NOT_COMPANY_EMAIL: 회사 이메일이 아님, PASSWORD_TOO_LONG: 비밀번호가 너무 긺, INVALID_REQUEST: 요청 형식이 맞지 않음")
	@ApiResponse(responseCode = "401", description = "LOGIN_REQUIRED: 만료된 토큰을 함께 보냄(토큰 없이 요청해야 함)")
	@ApiResponse(responseCode = "409", description = "DUPLICATE_EMAIL: 이미 가입했거나 승인을 기다리는 이메일")
	@SecurityRequirements
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public MemberResponse signUp(@Valid @RequestBody SignUpRequest request) {
		return memberService.signUp(request);
	}

}
