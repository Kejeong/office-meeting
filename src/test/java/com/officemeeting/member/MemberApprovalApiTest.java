package com.officemeeting.member;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.officemeeting.member.dto.MemberResponse;
import com.officemeeting.support.ApiTest;

class MemberApprovalApiTest extends ApiTest {

	private String admin;

	private String email;

	private Long memberId;

	@BeforeEach
	void signUpPendingMember() {
		admin = adminToken();
		email = newEmail();
		memberId = signUp(email, PASSWORD, "김구성").expectBody(MemberResponse.class).returnResult().getResponseBody()
			.id();
	}

	@Test
	@DisplayName("관리자가 승인하면 대기 목록에서 빠지고 로그인할 수 있다")
	void approve() {
		assertThat(pendingEmails()).contains(email);

		process("approve", admin).expectStatus().isOk().expectBody().jsonPath("$.status").isEqualTo("APPROVED");

		assertThat(pendingEmails()).doesNotContain(email);
		login(email, PASSWORD).expectStatus().isOk();
	}

	@Test
	@DisplayName("관리자가 거절하면 로그인할 수 없고, 같은 이메일로 다시 가입해 승인받을 수 있다")
	void rejectThenSignUpAgain() {
		process("reject", admin).expectStatus().isOk().expectBody().jsonPath("$.status").isEqualTo("REJECTED");
		expectError(login(email, PASSWORD), 403, "MEMBER_REJECTED");

		signUp(email, "new-password", "김새이름").expectStatus().isCreated().expectBody()
			.jsonPath("$.status").isEqualTo("PENDING")
			.jsonPath("$.name").isEqualTo("김새이름");

		process("approve", admin).expectStatus().isOk();
		login(email, "new-password").expectStatus().isOk();
		expectError(login(email, PASSWORD), 401, "LOGIN_FAILED");
	}

	@Test
	@DisplayName("이미 처리한 가입은 다시 처리할 수 없다")
	void alreadyProcessed() {
		process("approve", admin).expectStatus().isOk();

		expectError(process("approve", admin), 409, "ALREADY_PROCESSED");
		expectError(process("reject", admin), 409, "ALREADY_PROCESSED");
	}

	@Test
	@DisplayName("승인과 거절이 동시에 들어오면 하나만 처리된다")
	void concurrentApproveAndReject() {
		List<Integer> statuses = inParallel(
				List.of(() -> statusOf(process("approve", admin)), () -> statusOf(process("reject", admin))));

		assertThat(statuses).containsExactlyInAnyOrder(200, 409);
	}

	@Test
	@DisplayName("승인된 이메일로 다시 가입할 수 없고, 기존 비밀번호도 바뀌지 않는다")
	void approvedMemberCannotSignUpAgain() {
		process("approve", admin).expectStatus().isOk();

		expectError(signUp(email, "attacker-password", "다른 사람"), 409, "DUPLICATE_EMAIL");

		login(email, PASSWORD).expectStatus().isOk();
		expectError(login(email, "attacker-password"), 401, "LOGIN_FAILED");
	}

	@Test
	@DisplayName("없는 가입을 처리하면 404를 받는다")
	void unknownMember() {
		expectError(postWithToken("/api/admin/members/999999999/approve", admin), 404, "MEMBER_NOT_FOUND");
	}

	@Test
	@DisplayName("목록을 조회할 때 상태가 없거나 잘못되면 400을 받는다")
	void invalidStatus() {
		expectError(get("/api/admin/members", admin), 400, "INVALID_REQUEST");
		expectError(get("/api/admin/members?status=UNKNOWN", admin), 400, "INVALID_REQUEST");
	}

	@Test
	@DisplayName("구성원은 관리자 기능을 쓸 수 없다")
	void memberCannotUseAdminApi() {
		process("approve", admin).expectStatus().isOk();
		String member = loginToken(email, PASSWORD);

		expectError(get("/api/admin/members?status=PENDING", member), 403, "ACCESS_DENIED");
		expectError(process("approve", member), 403, "ACCESS_DENIED");
		expectError(process("reject", member), 403, "ACCESS_DENIED");
	}

	private List<String> pendingEmails() {
		return Arrays.stream(get("/api/admin/members?status=PENDING", admin).expectStatus().isOk()
			.expectBody(MemberResponse[].class).returnResult().getResponseBody()).map(MemberResponse::email).toList();
	}

	private RestTestClient.ResponseSpec process(String action,
			String token) {
		return postWithToken("/api/admin/members/" + memberId + "/" + action, token);
	}

}
