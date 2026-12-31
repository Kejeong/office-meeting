package com.officemeeting.reservation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.client.RestTestClient;

class ReservationCancelApiTest extends ReservationApiTest {

	private static final Map<String, String> REASON = Map.of("reason", "긴급 이사회가 잡혔습니다.");

	private String admin;

	private String member;

	private LocalDate date;

	@BeforeEach
	void setUp() {
		admin = adminToken();
		member = memberToken();
		date = unusedDate();
	}

	@Test
	@DisplayName("본인은 승인 대기와 확정 예약을 바로 취소하고, 그 시간은 다시 신청할 수 있다")
	void cancelOwn() {
		cancel(reserved(member, "RM-102", date), member).expectStatus().isOk().expectBody()
			.jsonPath("$.status").isEqualTo("CANCELLED");
		cancel(reserved(member, "RM-101", date), member).expectStatus().isOk().expectBody()
			.jsonPath("$.status").isEqualTo("CANCELLED");

		reserve(memberToken(), "RM-102", date, "10:00", "11:00").expectStatus().isCreated();
		reserve(memberToken(), "RM-101", date, "10:00", "11:00").expectStatus().isCreated();
	}

	@Test
	@DisplayName("다른 사람의 예약이나 없는 예약은 취소할 수 없다")
	void cannotCancelOthers() {
		Long id = reserved(member, "RM-101", date);

		expectError(cancel(id, memberToken()), 404, "RESERVATION_NOT_FOUND");
		expectError(cancel(id, admin), 404, "RESERVATION_NOT_FOUND");
		expectError(cancel(999999999L, member), 404, "RESERVATION_NOT_FOUND");
	}

	@Test
	@DisplayName("본인은 시작한 예약을 취소할 수 없다")
	void cannotCancelAfterStart() {
		Long id = reserved(member, "RM-101", date);
		moveToPast(id);

		expectError(cancel(id, member), 409, "RESERVATION_ALREADY_STARTED");
	}

	@Test
	@DisplayName("관리자가 사유를 적고 확정된 예약을 취소하면 예약자가 사유를 보고, 관리자가 그 시간을 예약할 수 있다")
	void cancelByAdmin() {
		Long id = reserved(member, "RM-101", date);

		cancelByAdmin(id, REASON, admin).expectStatus().isOk().expectBody()
			.jsonPath("$.status").isEqualTo("CANCELLED_BY_ADMIN");

		get("/api/reservations/me", member).expectBody()
			.jsonPath("$[0].status").isEqualTo("CANCELLED_BY_ADMIN")
			.jsonPath("$[0].reason").isEqualTo("긴급 이사회가 잡혔습니다.");
		reserve(admin, "RM-101", date, "10:00", "11:00").expectStatus().isCreated();
	}

	@Test
	@DisplayName("관리자는 이미 시작한 예약도 끝나기 전까지 취소할 수 있다")
	void cancelOngoingByAdmin() {
		Long ongoing = reserved(member, "RM-101", date);
		moveToWholeDay(ongoing, today());
		cancelByAdmin(ongoing, REASON, admin).expectStatus().isOk();

		Long ended = reserved(member, "RM-101", date);
		moveToWholeDay(ended, today().minusDays(1));

		expectError(cancelByAdmin(ended, REASON, admin), 409, "RESERVATION_ALREADY_ENDED");
	}

	@Test
	@DisplayName("관리자 취소는 사유가 필요하고 관리자만 할 수 있다")
	void adminCancelNeedsReasonAndRole() {
		Long id = reserved(member, "RM-101", date);

		expectError(cancelByAdmin(id, Map.of("reason", " "), admin), 400, "INVALID_INPUT");
		expectError(cancelByAdmin(id, REASON, member), 403, "ACCESS_DENIED");
		expectError(cancelByAdmin(999999999L, REASON, admin), 404, "RESERVATION_NOT_FOUND");
	}

	@Test
	@DisplayName("관리자는 승인 대기 신청이나 이미 취소된 예약을 취소할 수 없다")
	void adminCancelsOnlyConfirmed() {
		Long pending = reserved(member, "RM-102", date);
		Long cancelled = reserved(member, "RM-101", date);
		cancel(cancelled, member).expectStatus().isOk();

		expectError(cancelByAdmin(pending, REASON, admin), 409, "RESERVATION_NOT_CONFIRMED");
		expectError(cancelByAdmin(cancelled, REASON, admin), 409, "RESERVATION_NOT_CONFIRMED");
	}

	@Test
	@DisplayName("거절되거나 취소된 예약은 다시 취소하거나 제목을 수정할 수 없다")
	void closedReservation() {
		Long cancelled = reserved(member, "RM-101", date);
		cancel(cancelled, member).expectStatus().isOk();
		Long rejected = reserved(member, "RM-102", date);
		postWithToken("/api/admin/reservations/" + rejected + "/reject", REASON, admin).expectStatus().isOk();

		Long cancelledByAdmin = reserved(member, "RM-101", date);
		cancelByAdmin(cancelledByAdmin, REASON, admin).expectStatus().isOk();

		for (Long id : List.of(cancelled, rejected, cancelledByAdmin)) {
			expectError(cancel(id, member), 409, "RESERVATION_CLOSED");
			expectError(edit(id, "바꾼 제목", null, member), 409, "RESERVATION_CLOSED");
		}
	}

	@Test
	@DisplayName("승인과 본인 취소가 동시에 들어와도 취소된 예약이 확정으로 바뀌지 않는다")
	void concurrentApproveAndCancel() {
		Long id = reserved(member, "RM-102", date);

		List<String> results = inParallel(List.of(() -> resultOf(cancel(id, member)),
				() -> resultOf(postWithToken("/api/admin/reservations/" + id + "/approve", admin))));

		assertThat(results.get(0)).isEqualTo("200");
		assertThat(results.get(1)).isIn("200", "409 ALREADY_PROCESSED");
		get("/api/reservations/me", member).expectBody().jsonPath("$[0].status").isEqualTo("CANCELLED");
	}

	@Test
	@DisplayName("본인 취소와 관리자 취소가 동시에 들어오면 하나만 처리된다")
	void concurrentCancels() {
		Long id = reserved(member, "RM-101", date);

		List<String> results = inParallel(
				List.of(() -> resultOf(cancel(id, member)), () -> resultOf(cancelByAdmin(id, REASON, admin))));

		assertThat(results).isIn(List.of("200", "409 RESERVATION_NOT_CONFIRMED"),
				List.of("409 RESERVATION_CLOSED", "200"));
		get("/api/reservations/me", member).expectBody().jsonPath("$[0].status")
			.isEqualTo(results.getFirst().equals("200") ? "CANCELLED" : "CANCELLED_BY_ADMIN");
	}

	private RestTestClient.ResponseSpec cancel(Long id, String token) {
		return postWithToken("/api/reservations/" + id + "/cancel", token);
	}

	private RestTestClient.ResponseSpec cancelByAdmin(Long id, Map<String, String> body, String token) {
		return postWithToken("/api/admin/reservations/" + id + "/cancel", body, token);
	}

	/** 진행 중이거나 막 끝난 예약을 만들려고 그날 00:00~24:00으로 옮긴다. */
	private void moveToWholeDay(Long id, LocalDate date) {
		jdbcClient.sql("update reservation set reservation_date = ?, start_minute = 0, end_minute = 1440 where id = ?")
			.params(date, id).update();
	}

}
