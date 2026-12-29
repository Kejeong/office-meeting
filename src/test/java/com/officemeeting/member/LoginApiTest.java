package com.officemeeting.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ProblemDetail;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import com.officemeeting.member.dto.LoginResponse;
import com.officemeeting.support.ApiTest;

class LoginApiTest extends ApiTest {

	private static final String PENDING_LIST = "/api/admin/members?status=PENDING";

	@Autowired
	private JwtEncoder jwtEncoder;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Test
	@DisplayName("서버 설정으로 만들어진 첫 관리자가 로그인하면 8시간 동안 쓸 수 있는 토큰을 받는다")
	void firstAdminLogsIn() {
		LoginResponse response = login(ADMIN_EMAIL, ADMIN_PASSWORD).expectStatus().isOk()
			.expectBody(LoginResponse.class).returnResult().getResponseBody();

		assertThat(response.expiresAt()).isCloseTo(Instant.now().plus(Duration.ofHours(8)),
				within(1, ChronoUnit.MINUTES));
		get(PENDING_LIST, response.accessToken()).expectStatus().isOk();
	}

	@Test
	@DisplayName("이메일의 대소문자가 달라도 로그인할 수 있다")
	void emailIsCaseInsensitive() {
		login(ADMIN_EMAIL.toUpperCase(Locale.ROOT), ADMIN_PASSWORD).expectStatus().isOk();
	}

	@Test
	@DisplayName("없는 이메일과 틀린 비밀번호는 똑같은 응답을 받아 구분할 수 없다")
	void wrongEmailAndWrongPasswordLookTheSame() {
		ProblemDetail unknownEmail = loginFailure(newEmail(), PASSWORD);
		ProblemDetail wrongPassword = loginFailure(ADMIN_EMAIL, "wrong-password");

		assertThat(unknownEmail).isEqualTo(wrongPassword);
		assertThat(unknownEmail.getProperties()).containsEntry("code", "LOGIN_FAILED");
	}

	@Test
	@DisplayName("승인 전에는 비밀번호가 맞을 때만 승인 대기 중이라고 알려주고 로그인시키지 않는다")
	void pendingMemberCannotLogIn() {
		String email = newEmail();
		signUp(email, PASSWORD, "김대기").expectStatus().isCreated();

		expectError(login(email, PASSWORD), 403, "MEMBER_PENDING");
		expectError(login(email, "wrong-password"), 401, "LOGIN_FAILED");
	}

	@Test
	@DisplayName("토큰이 없거나 위조된 토큰이면 401을 받는다")
	void missingOrForgedToken() {
		String token = adminToken();
		String forged = token.substring(0, token.lastIndexOf('.') + 1) + "A".repeat(43);

		expectError(client.get().uri(PENDING_LIST).exchange(), 401, "LOGIN_REQUIRED");
		expectError(get(PENDING_LIST, forged), 401, "LOGIN_REQUIRED");
		expectError(postWithToken("/api/auth/login", forged), 401, "LOGIN_REQUIRED"); // 토큰이 필요 없는 API도 보낸 토큰은 검사한다
	}

	@Test
	@DisplayName("요청 형식이 잘못돼도 오류 응답에 code가 있다")
	void malformedRequest() {
		post("/api/auth/login", "{").expectStatus().isBadRequest().expectBody()
			.jsonPath("$.code").isEqualTo("INVALID_REQUEST")
			.jsonPath("$.detail").isEqualTo("요청 형식이 맞지 않습니다.");
		expectError(client.get().uri("/api/auth/login").headers(headers -> headers.setBearerAuth(adminToken()))
			.exchange(), 405, "INVALID_REQUEST");
	}

	@Test
	@DisplayName("만료된 토큰이면 401을 받는다")
	void expiredToken() {
		String adminId = jwtDecoder.decode(adminToken()).getSubject();
		Instant issuedAt = Instant.now().minus(Duration.ofHours(9));
		JwtClaimsSet claims = JwtClaimsSet.builder().subject(adminId).issuedAt(issuedAt)
			.expiresAt(issuedAt.plus(Duration.ofHours(8))).build();
		String expired = jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();

		expectError(get(PENDING_LIST, expired), 401, "LOGIN_REQUIRED");
	}

	private ProblemDetail loginFailure(String email, String password) {
		return login(email, password).expectStatus().isUnauthorized().expectBody(ProblemDetail.class).returnResult()
			.getResponseBody();
	}

}
