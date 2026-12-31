package com.officemeeting.reservation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.officemeeting.reservation.dto.ReservationResponse;

class ReservationViewApiTest extends ReservationApiTest {

	private String owner;

	private LocalDate date;

	@BeforeEach
	void setUp() {
		owner = memberToken();
		date = unusedDate();
	}

	@Test
	@DisplayName("시간표에는 그 장소와 날짜의 예약만 시간 순서로 보인다")
	void timetable() {
		reserve(owner, "RM-102", date, "13:00", "14:00").expectStatus().isCreated();
		reserve(owner, "RM-102", date, "10:00", "11:00").expectStatus().isCreated();
		reserve(owner, "RM-101", date, "10:00", "11:00").expectStatus().isCreated();
		reserve(owner, "RM-102", unusedDate(), "15:00", "16:00").expectStatus().isCreated();

		timetable("RM-102", owner).expectStatus().isOk().expectBody()
			.jsonPath("$.length()").isEqualTo(2)
			.jsonPath("$[0].startTime").isEqualTo("10:00")
			.jsonPath("$[0].endTime").isEqualTo("11:00")
			.jsonPath("$[1].startTime").isEqualTo("13:00");
	}

	@Test
	@DisplayName("시간표에서 다른 구성원의 예약은 이름, 시간, 상태만 보이고, 본인과 관리자는 예약 번호와 제목도 본다")
	void titleIsVisibleToOwnerAndAdmin() {
		long id = reserved(owner, "RM-101", date);

		timetable("RM-101", memberToken("이조회")).expectStatus().isOk().expectBody(Map[].class)
			.value(slots -> assertThat(withoutNulls(slots[0])).containsOnly(Map.entry("memberName", "김구성"),
					Map.entry("startTime", "10:00"), Map.entry("endTime", "11:00"), Map.entry("status", "CONFIRMED")));
		for (String token : List.of(owner, adminToken())) {
			timetable("RM-101", token).expectBody()
				.jsonPath("$[0].id").isEqualTo(id)
				.jsonPath("$[0].title").isEqualTo("주간 회의");
		}
	}

	@Test
	@DisplayName("거절된 신청은 시간표에 보이지 않는다")
	void rejectedIsHidden() {
		Long id = reserved(owner, "RM-102", date);
		postWithToken("/api/admin/reservations/" + id + "/reject", Map.of("reason", "행사 준비"), adminToken())
			.expectStatus().isOk();

		timetable("RM-102", owner).expectStatus().isOk().expectBody().jsonPath("$").isEmpty();
	}

	@Test
	@DisplayName("없는 장소의 시간표는 404, 날짜가 없거나 잘못되면 400을 받는다")
	void invalidTimetable() {
		expectError(timetable("RM-999", owner), 404, "PLACE_NOT_FOUND");
		expectError(get("/api/places/RM-101/reservations", owner), 400, "INVALID_REQUEST");
		expectError(get("/api/places/RM-101/reservations?date=2027-02-30", owner), 400, "INVALID_REQUEST");
	}

	@Test
	@DisplayName("내 예약에는 내가 신청한 예약만 최근 날짜부터 보인다")
	void myReservations() {
		LocalDate later = unusedDate();
		reserve(owner, "RM-102", date, "10:00", "11:00").expectStatus().isCreated();
		reserve(owner, "RM-101", later, "10:00", "11:00").expectStatus().isCreated();
		reserve(memberToken(), "RM-101", date, "10:00", "11:00").expectStatus().isCreated();

		ReservationResponse[] mine = get("/api/reservations/me", owner).expectStatus().isOk()
			.expectBody(ReservationResponse[].class).returnResult().getResponseBody();

		assertThat(Arrays.stream(mine).map(ReservationResponse::date)).containsExactly(later, date);
		assertThat(mine[1].placeName()).isEqualTo("제우스 (대회의실)");
		assertThat(mine[1].title()).isEqualTo("주간 회의");
	}

	@Test
	@DisplayName("시작 전에는 제목과 설명을 바꿀 수 있고, 설명을 비우면 지워진다")
	void editDetails() {
		Long id = reserved(owner, "RM-101", date);

		edit(id, "분기 회의", "자료 지참", owner).expectStatus().isOk().expectBody()
			.jsonPath("$.title").isEqualTo("분기 회의")
			.jsonPath("$.description").isEqualTo("자료 지참");
		edit(id, "분기 회의", null, owner).expectStatus().isOk();

		get("/api/reservations/me", owner).expectBody()
			.jsonPath("$[0].title").isEqualTo("분기 회의")
			.jsonPath("$[0].description").isEmpty();
	}

	@Test
	@DisplayName("다른 사람의 예약이나 없는 예약은 수정할 수 없고, 제목은 비울 수 없다")
	void cannotEdit() {
		Long id = reserved(owner, "RM-101", date);

		expectError(edit(id, "바꾼 제목", null, memberToken()), 404, "RESERVATION_NOT_FOUND");
		expectError(edit(id, "바꾼 제목", null, adminToken()), 404, "RESERVATION_NOT_FOUND");
		expectError(edit(999999999L, "바꾼 제목", null, owner), 404, "RESERVATION_NOT_FOUND");
		expectError(edit(id, " ", null, owner), 400, "INVALID_INPUT");
	}

	@Test
	@DisplayName("시작 시각이 지난 예약은 수정할 수 없다")
	void cannotEditAfterStart() {
		Long id = reserved(owner, "RM-101", date);
		moveToPast(id);

		expectError(edit(id, "바꾼 제목", null, owner), 409, "RESERVATION_ALREADY_STARTED");
	}

	private RestTestClient.ResponseSpec timetable(String placeId, String token) {
		return get("/api/places/" + placeId + "/reservations?date=" + date, token);
	}

	private static Map<String, Object> withoutNulls(Map<?, ?> slot) {
		Map<String, Object> result = new HashMap<>();
		slot.forEach((key, value) -> {
			if (value != null) {
				result.put((String) key, value);
			}
		});
		return result;
	}

}
