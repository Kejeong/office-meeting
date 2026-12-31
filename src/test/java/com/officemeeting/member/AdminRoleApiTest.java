package com.officemeeting.member;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.officemeeting.member.dto.MemberResponse;
import com.officemeeting.member.entity.MemberRole;
import com.officemeeting.support.ApiTest;

class AdminRoleApiTest extends ApiTest {

	@Autowired
	private JdbcClient jdbcClient;

	private String admin;

	private String email;

	private Long memberId;

	private String member;

	@BeforeEach
	void setUpMember() {
		leaveOnlyFirstAdmin();
		admin = adminToken();
		email = newEmail();
		memberId = signUp(email, PASSWORD, "김구성").expectBody(MemberResponse.class).returnResult().getResponseBody()
			.id();
		postWithToken("/api/admin/members/" + memberId + "/approve", admin).expectStatus().isOk();
		member = loginToken(email, PASSWORD);
	}

	/** 첫 관리자는 모든 테스트가 함께 쓰므로, 관리자가 바뀌었으면 되돌린다. */
	@AfterEach
	void leaveOnlyFirstAdmin() {
		jdbcClient.sql("update member set role = 'MEMBER' where email <> ?").param(ADMIN_EMAIL).update();
		jdbcClient.sql("update member set role = 'ADMIN', status = 'APPROVED' where email = ?").param(ADMIN_EMAIL)
			.update();
	}

	@Test
	@DisplayName("관리자로 지정하면 이미 받은 토큰으로 바로 관리자 기능을 쓰고, 해제하면 바로 쓸 수 없다")
	void grantAndRevoke() {
		expectError(get("/api/admin/reservations", member), 403, "ACCESS_DENIED");

		grant(memberId, admin).expectStatus().isOk().expectBody().jsonPath("$.role").isEqualTo("ADMIN");
		get("/api/admin/reservations", member).expectStatus().isOk();

		revoke(memberId, admin).expectStatus().isOk().expectBody().jsonPath("$.role").isEqualTo("MEMBER");
		expectError(get("/api/admin/reservations", member), 403, "ACCESS_DENIED");
	}

	@Test
	@DisplayName("마지막 관리자는 해제할 수 없고, 다른 관리자가 생기면 해제할 수 있다")
	void lastAdmin() {
		expectError(revoke(firstAdminId(), admin), 409, "LAST_ADMIN");
		assertThat(adminIds()).containsExactly(firstAdminId());

		grant(memberId, admin).expectStatus().isOk();
		revoke(firstAdminId(), member).expectStatus().isOk();

		expectError(revoke(memberId, member), 409, "LAST_ADMIN");
	}

	@Test
	@DisplayName("마지막 관리자는 비활성화할 수 없고, 비활성화된 관리자는 남은 관리자로 세지 않는다")
	void deactivateAdmin() {
		expectError(deactivate(firstAdminId(), admin), 409, "LAST_ADMIN");

		grant(memberId, admin).expectStatus().isOk();
		deactivate(memberId, admin).expectStatus().isOk();

		expectError(revoke(firstAdminId(), admin), 409, "LAST_ADMIN");
	}

	@Test
	@DisplayName("관리자 두 명이 서로를 동시에 해제해도 한 명은 남는다")
	void concurrentRevokes() {
		Long firstAdminId = firstAdminId();
		grant(memberId, admin).expectStatus().isOk();

		List<Integer> statuses = inParallel(List.of(() -> statusOf(revoke(memberId, admin)),
				() -> statusOf(revoke(firstAdminId, member))));

		// 늦은 요청은 마지막 관리자라서 409를 받거나, 이미 해제되어 403을 받는다
		assertThat(statuses).containsOnlyOnce(200).containsAnyOf(403, 409);
		assertThat(jdbcClient.sql("select count(*) from member where role = 'ADMIN'").query(Integer.class).single())
			.isEqualTo(1);
	}

	@Test
	@DisplayName("이미 관리자인 사람을 지정하거나 관리자가 아닌 사람을 해제하면 그대로 둔다")
	void alreadyInRole() {
		revoke(memberId, admin).expectStatus().isOk().expectBody().jsonPath("$.role").isEqualTo("MEMBER");

		grant(memberId, admin).expectStatus().isOk();
		grant(memberId, admin).expectStatus().isOk().expectBody().jsonPath("$.role").isEqualTo("ADMIN");
	}

	@Test
	@DisplayName("승인되지 않은 구성원은 관리자로 지정할 수 없다")
	void pendingMember() {
		Long pendingId = signUp(newEmail(), PASSWORD, "김대기").expectBody(MemberResponse.class).returnResult()
			.getResponseBody().id();

		expectError(grant(pendingId, admin), 409, "MEMBER_NOT_APPROVED");
	}

	@Test
	@DisplayName("없는 구성원을 지정하거나 해제하면 404를 받는다")
	void unknownMember() {
		expectError(grant(999999999L, admin), 404, "MEMBER_NOT_FOUND");
		expectError(revoke(999999999L, admin), 404, "MEMBER_NOT_FOUND");
	}

	@Test
	@DisplayName("구성원은 관리자를 지정하거나 해제할 수 없다")
	void memberCannotChangeRole() {
		expectError(grant(memberId, member), 403, "ACCESS_DENIED");
		expectError(revoke(firstAdminId(), member), 403, "ACCESS_DENIED");
	}

	private RestTestClient.ResponseSpec grant(Long id, String token) {
		return postWithToken("/api/admin/members/" + id + "/grant-admin", token);
	}

	private RestTestClient.ResponseSpec revoke(Long id, String token) {
		return postWithToken("/api/admin/members/" + id + "/revoke-admin", token);
	}

	private RestTestClient.ResponseSpec deactivate(Long id, String token) {
		return postWithToken("/api/admin/members/" + id + "/deactivate", token);
	}

	private Long firstAdminId() {
		return approvedMembers().stream().filter(found -> found.email().equals(ADMIN_EMAIL)).findFirst().orElseThrow()
			.id();
	}

	private List<Long> adminIds() {
		return approvedMembers().stream().filter(found -> found.role() == MemberRole.ADMIN).map(MemberResponse::id)
			.toList();
	}

	private List<MemberResponse> approvedMembers() {
		return Arrays.asList(get("/api/admin/members?status=APPROVED", admin).expectStatus().isOk()
			.expectBody(MemberResponse[].class).returnResult().getResponseBody());
	}

}
