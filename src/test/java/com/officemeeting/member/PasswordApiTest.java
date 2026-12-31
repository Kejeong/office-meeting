package com.officemeeting.member;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.officemeeting.member.dto.MemberResponse;
import com.officemeeting.member.dto.TemporaryPasswordResponse;
import com.officemeeting.support.ApiTest;

class PasswordApiTest extends ApiTest {

	private static final String NEW_PASSWORD = "new-password-1234";

	private String admin;

	private String email;

	private Long memberId;

	private String member;

	@BeforeEach
	void setUpMember() {
		admin = adminToken();
		email = newEmail();
		memberId = signUpPending(email);
		postWithToken("/api/admin/members/" + memberId + "/approve", admin).expectStatus().isOk();
		member = loginToken(email, PASSWORD);
	}

	@Test
	@DisplayName("임시 비밀번호를 발급하면 이전 비밀번호는 쓸 수 없고, 임시 비밀번호로 로그인해 새 비밀번호로 바꾼다")
	void issueThenChange() {
		String temporary = issued();

		expectError(login(email, PASSWORD), 401, "LOGIN_FAILED");
		String token = loginToken(email, temporary);

		changePassword(temporary, NEW_PASSWORD, token).expectStatus().isNoContent();
		login(email, NEW_PASSWORD).expectStatus().isOk();
		expectError(login(email, temporary), 401, "LOGIN_FAILED");
	}

	@Test
	@DisplayName("임시 비밀번호는 발급할 때마다 달라지고, 마지막에 받은 것만 쓸 수 있다")
	void issueAgain() {
		String first = issued();
		String second = issued();

		assertThat(second).isNotEqualTo(first).hasSizeGreaterThanOrEqualTo(8);
		expectError(login(email, first), 401, "LOGIN_FAILED");
		login(email, second).expectStatus().isOk();
	}

	@Test
	@DisplayName("승인된 구성원에게만 임시 비밀번호를 발급할 수 있다")
	void issueOnlyToApproved() {
		expectError(issue(signUpPending(newEmail()), admin), 409, "MEMBER_NOT_APPROVED");
		expectError(issue(999999999L, admin), 404, "MEMBER_NOT_FOUND");

		postWithToken("/api/admin/members/" + memberId + "/deactivate", admin).expectStatus().isOk();
		expectError(issue(memberId, admin), 409, "MEMBER_NOT_APPROVED");
	}

	@Test
	@DisplayName("구성원은 임시 비밀번호를 발급할 수 없다")
	void memberCannotIssue() {
		expectError(issue(memberId, member), 403, "ACCESS_DENIED");

		login(email, PASSWORD).expectStatus().isOk();
	}

	@Test
	@DisplayName("현재 비밀번호가 틀리면 비밀번호를 바꿀 수 없다")
	void wrongCurrentPassword() {
		expectError(changePassword("wrong-password", NEW_PASSWORD, member), 400, "WRONG_PASSWORD");
		expectError(changePassword("a".repeat(73), NEW_PASSWORD, member), 400, "WRONG_PASSWORD");

		login(email, PASSWORD).expectStatus().isOk();
		expectError(login(email, NEW_PASSWORD), 401, "LOGIN_FAILED");
	}

	@Test
	@DisplayName("새 비밀번호는 가입할 때와 같은 규칙을 따른다")
	void newPasswordRules() {
		expectError(changePassword(PASSWORD, "short", member), 400, "INVALID_INPUT");
		expectError(changePassword(PASSWORD, " ".repeat(8), member), 400, "INVALID_INPUT");
		expectError(changePassword(PASSWORD, "a".repeat(73), member), 400, "PASSWORD_TOO_LONG");
	}

	@Test
	@DisplayName("비밀번호 변경이 동시에 들어오면 하나만 처리된다")
	void concurrentChanges() {
		List<Integer> statuses = inParallel(List.of(() -> statusOf(changePassword(PASSWORD, "first-password", member)),
				() -> statusOf(changePassword(PASSWORD, "second-password", member))));

		assertThat(statuses).containsExactlyInAnyOrder(204, 400);
	}

	@Test
	@DisplayName("로그인하지 않으면 비밀번호를 바꿀 수 없다")
	void loginRequired() {
		expectError(client.put().uri("/api/members/me/password").contentType(MediaType.APPLICATION_JSON)
			.body(Map.of("currentPassword", PASSWORD, "newPassword", NEW_PASSWORD)).exchange(), 401,
				"LOGIN_REQUIRED");
	}

	private String issued() {
		return issue(memberId, admin).expectStatus().isOk().expectBody(TemporaryPasswordResponse.class).returnResult()
			.getResponseBody().temporaryPassword();
	}

	private RestTestClient.ResponseSpec issue(Long id, String token) {
		return postWithToken("/api/admin/members/" + id + "/temporary-password", token);
	}

	private RestTestClient.ResponseSpec changePassword(String current, String next, String token) {
		return client.put().uri("/api/members/me/password").headers(headers -> headers.setBearerAuth(token))
			.contentType(MediaType.APPLICATION_JSON)
			.body(Map.of("currentPassword", current, "newPassword", next)).exchange();
	}

	private Long signUpPending(String email) {
		return signUp(email, PASSWORD, "김구성").expectBody(MemberResponse.class).returnResult().getResponseBody().id();
	}

}
