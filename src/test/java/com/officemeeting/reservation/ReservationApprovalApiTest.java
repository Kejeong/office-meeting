package com.officemeeting.reservation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.client.RestTestClient;

class ReservationApprovalApiTest extends ReservationApiTest {

	private static final Map<String, String> REASON = Map.of("reason", "행사 준비로 사용할 수 없습니다.");

	private String admin;

	private String member;

	private LocalDate date;

	private Long id;

	@BeforeEach
	void setUp() {
		admin = adminToken();
		member = memberToken("박신청");
		date = unusedDate();
		id = reserved(member, "RM-102", date);
	}

	@Test
	@DisplayName("관리자가 승인하면 확정된다")
	void approve() {
		approve(id, admin).expectStatus().isOk().expectBody()
			.jsonPath("$.status").isEqualTo("CONFIRMED");

		get("/api/reservations/me", member).expectBody()
			.jsonPath("$[0].status").isEqualTo("CONFIRMED")
			.jsonPath("$[0].reason").isEmpty();
	}

	@Test
	@DisplayName("관리자는 자기 신청도 승인할 수 있다")
	void approveOwn() {
		approve(reserved(admin, "RM-102", unusedDate()), admin).expectStatus().isOk().expectBody()
			.jsonPath("$.status").isEqualTo("CONFIRMED");
	}

	@Test
	@DisplayName("관리자가 사유를 적고 거절하면 신청한 사람이 사유를 보고, 그 시간은 다시 신청할 수 있다")
	void reject() {
		reject(id, REASON, admin).expectStatus().isOk().expectBody()
			.jsonPath("$.status").isEqualTo("REJECTED");

		get("/api/reservations/me", member).expectBody()
			.jsonPath("$[0].status").isEqualTo("REJECTED")
			.jsonPath("$[0].reason").isEqualTo("행사 준비로 사용할 수 없습니다.");
		reserve(memberToken(), "RM-102", date, "10:00", "11:00").expectStatus().isCreated();
	}

	@Test
	@DisplayName("사유 없이 거절할 수 없다")
	void rejectWithoutReason() {
		expectError(reject(id, Map.of(), admin), 400, "INVALID_INPUT");
		expectError(reject(id, Map.of("reason", " "), admin), 400, "INVALID_INPUT");
		expectError(reject(id, Map.of("reason", "가".repeat(501)), admin), 400, "INVALID_INPUT");
	}

	@Test
	@DisplayName("이미 처리한 신청이나 승인이 필요 없는 예약은 다시 처리할 수 없다")
	void alreadyProcessed() {
		approve(id, admin).expectStatus().isOk();

		expectError(approve(id, admin), 409, "ALREADY_PROCESSED");
		expectError(reject(id, REASON, admin), 409, "ALREADY_PROCESSED");
		expectError(approve(reserved(member, "RM-101", date), admin), 409, "ALREADY_PROCESSED");
	}

	@Test
	@DisplayName("승인과 거절이 동시에 들어오면 하나만 처리된다")
	void concurrentApproveAndReject() {
		List<String> results = inParallel(
				List.of(() -> resultOf(approve(id, admin)), () -> resultOf(reject(id, REASON, admin))));

		assertThat(results).containsExactlyInAnyOrder("200", "409 ALREADY_PROCESSED");
		get("/api/reservations/me", member).expectBody()
			.jsonPath("$[0].status").isEqualTo(results.getFirst().equals("200") ? "CONFIRMED" : "REJECTED");
	}

	@Test
	@DisplayName("승인과 제목 수정이 동시에 들어와도 둘 다 반영된다")
	void concurrentApproveAndEdit() {
		List<String> results = inParallel(List.of(() -> resultOf(approve(id, admin)),
				() -> resultOf(edit(id, "바꾼 제목", null, member))));

		assertThat(results).containsOnly("200");
		get("/api/reservations/me", member).expectBody()
			.jsonPath("$[0].status").isEqualTo("CONFIRMED")
			.jsonPath("$[0].title").isEqualTo("바꾼 제목");
	}

	@Test
	@DisplayName("시작 시각이 지난 신청은 승인하거나 거절할 수 없다")
	void alreadyStarted() {
		moveToPast(id);

		expectError(approve(id, admin), 409, "RESERVATION_ALREADY_STARTED");
		expectError(reject(id, REASON, admin), 409, "RESERVATION_ALREADY_STARTED");
	}

	@Test
	@DisplayName("대기 목록에는 승인 대기인 신청만 시작이 가까운 순서로 보인다")
	void pendingList() {
		Long later = idOf(reserve(member, "RM-102", date, "15:00", "16:00"));
		Long earlier = idOf(reserve(member, "RM-102", date, "09:00", "10:00"));
		Long nextDay = reserved(member, "RM-102", unusedDate());
		Long approved = idOf(reserve(member, "RM-102", date, "12:00", "13:00"));
		approve(approved, admin).expectStatus().isOk();

		List<Map<String, Object>> pending = pending();

		assertThat(pending).extracting(item -> ((Number) item.get("id")).longValue())
			.containsSubsequence(earlier, id, later, nextDay)
			.doesNotContain(approved);
		assertThat(pending).filteredOn(item -> ((Number) item.get("id")).longValue() == id).first()
			.satisfies(item -> assertThat(item).containsEntry("memberName", "박신청")
				.containsEntry("placeName", "제우스 (대회의실)")
				.containsEntry("title", "주간 회의"));
	}

	@Test
	@DisplayName("관리자가 아니면 처리할 수 없고, 없는 예약은 404를 받는다")
	void adminOnly() {
		expectError(get("/api/admin/reservations", member), 403, "ACCESS_DENIED");
		expectError(approve(id, member), 403, "ACCESS_DENIED");
		expectError(reject(id, REASON, member), 403, "ACCESS_DENIED");
		expectError(approve(999999999L, admin), 404, "RESERVATION_NOT_FOUND");
	}

	@SuppressWarnings("unchecked")
	private List<Map<String, Object>> pending() {
		return get("/api/admin/reservations", admin).expectStatus().isOk().expectBody(List.class).returnResult()
			.getResponseBody();
	}

	private RestTestClient.ResponseSpec approve(Long id, String token) {
		return postWithToken("/api/admin/reservations/" + id + "/approve", token);
	}

	private RestTestClient.ResponseSpec reject(Long id, Map<String, String> body, String token) {
		return postWithToken("/api/admin/reservations/" + id + "/reject", body, token);
	}

}
