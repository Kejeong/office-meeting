package com.officemeeting.member.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.officemeeting.member.dto.LoginRequest;
import com.officemeeting.member.dto.LoginResponse;
import com.officemeeting.member.service.AuthService;

@Tag(name = "로그인")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

	private final AuthService authService;

	@Operation(summary = "로그인", description = "8시간 동안 쓸 수 있는 토큰을 받는다. 승인된 계정만 로그인할 수 있다.")
	@ApiResponse(responseCode = "200", description = "토큰 발급")
	@ApiResponse(responseCode = "400", description = "INVALID_INPUT: 이메일이나 비밀번호가 비어 있음, INVALID_REQUEST: 요청 형식이 맞지 않음")
	@ApiResponse(responseCode = "401", description = "LOGIN_FAILED: 이메일 또는 비밀번호가 맞지 않음, LOGIN_REQUIRED: 만료된 토큰을 함께 보냄(토큰 없이 요청해야 함)")
	@ApiResponse(responseCode = "403", description = "MEMBER_PENDING: 가입 승인 대기 중, MEMBER_REJECTED: 가입이 거절됨")
	@SecurityRequirements // 토큰이 필요 없다
	@PostMapping("/login")
	public LoginResponse login(@Valid @RequestBody LoginRequest request) {
		return authService.login(request);
	}

}
