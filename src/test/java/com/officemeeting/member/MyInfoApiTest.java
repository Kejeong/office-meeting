package com.officemeeting.member;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.officemeeting.member.dto.MemberResponse;
import com.officemeeting.support.ApiTest;

class MyInfoApiTest extends ApiTest {

	@Test
	@DisplayName("로그인한 구성원은 자신의 이름과 권한을 조회한다")
	void member() {
		String email = newEmail();
		Long id = signUp(email, PASSWORD, "김하늘").expectBody(MemberResponse.class)
			.returnResult().getResponseBody().id();
		postWithToken("/api/admin/members/" + id + "/approve", adminToken()).expectStatus().isOk();

		get("/api/members/me", loginToken(email, PASSWORD)).expectStatus().isOk().expectBody()
			.jsonPath("$.id").isEqualTo(id)
			.jsonPath("$.email").isEqualTo(email)
			.jsonPath("$.name").isEqualTo("김하늘")
			.jsonPath("$.role").isEqualTo("MEMBER")
			.jsonPath("$.status").isEqualTo("APPROVED")
			.jsonPath("$.passwordHash").doesNotExist();
	}

	@Test
	@DisplayName("관리자는 관리자 권한으로 조회된다")
	void admin() {
		get("/api/members/me", adminToken()).expectStatus().isOk().expectBody()
			.jsonPath("$.email").isEqualTo(ADMIN_EMAIL)
			.jsonPath("$.role").isEqualTo("ADMIN");
	}

	@Test
	@DisplayName("로그인하지 않으면 조회할 수 없다")
	void withoutLogin() {
		expectError(client.get().uri("/api/members/me").exchange(), 401, "LOGIN_REQUIRED");
	}

}
