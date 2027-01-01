package com.officemeeting.member.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.officemeeting.member.dto.MemberResponse;
import com.officemeeting.member.dto.PasswordChangeRequest;
import com.officemeeting.member.dto.SignUpRequest;
import com.officemeeting.member.service.MemberService;

@Tag(name = "가입과 내 정보")
@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

	private final MemberService memberService;

	@Operation(summary = "가입 신청", description = "회사 이메일로 신청하고, 관리자가 승인하면 로그인할 수 있다. 거절된 이메일은 다시 신청할 수 있다.")
	@ApiResponse(responseCode = "400", description = "NOT_COMPANY_EMAIL: 회사 이메일이 아님, PASSWORD_TOO_LONG: 비밀번호가 너무 긺")
	@ApiResponse(responseCode = "409", description = "DUPLICATE_EMAIL: 이미 가입했거나 승인을 기다리는 이메일")
	@SecurityRequirements
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public MemberResponse signUp(@Valid @RequestBody SignUpRequest request) {
		return memberService.signUp(request);
	}

	@Operation(summary = "내 정보 조회", description = "로그인한 본인의 이메일, 이름, 권한, 상태를 보여준다.")
	@GetMapping("/me")
	public MemberResponse getMe(@AuthenticationPrincipal Jwt jwt) {
		return memberService.getMe(Long.valueOf(jwt.getSubject()));
	}

	@Operation(summary = "내 비밀번호 변경", description = "이미 로그인한 토큰은 만료될 때까지(최대 8시간) 쓸 수 있다.")
	@ApiResponse(responseCode = "400", description = "WRONG_PASSWORD: 현재 비밀번호가 맞지 않음, PASSWORD_TOO_LONG: 비밀번호가 너무 긺")
	@PutMapping("/me/password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void changePassword(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PasswordChangeRequest request) {
		memberService.changePassword(Long.valueOf(jwt.getSubject()), request);
	}

}
