package com.officemeeting.reservation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.officemeeting.global.time.DayMinute;

class ReservationRequestApiTest extends ReservationApiTest {

	private String member;

	private LocalDate date;

	@BeforeEach
	void setUp() {
		member = memberToken();
		date = unusedDate();
	}

	@Test
	@DisplayName("승인이 필요 없는 장소는 신청하면 바로 확정된다")
	void confirmedImmediately() {
		reserve(member, "RM-101", date, "10:00", "11:00").expectStatus().isCreated().expectBody()
			.jsonPath("$.status").isEqualTo("CONFIRMED")
			.jsonPath("$.placeName").isEqualTo("아폴로")
			.jsonPath("$.date").isEqualTo(date.toString())
			.jsonPath("$.startTime").isEqualTo("10:00")
			.jsonPath("$.endTime").isEqualTo("11:00")
			.jsonPath("$.title").isEqualTo("주간 회의");
	}

	@Test
	@DisplayName("승인이 필요한 장소는 신청하면 승인 대기가 되고, 그 시간을 다른 사람이 신청할 수 없다")
	void pendingHoldsTime() {
		reserve(member, "RM-102", date, "10:00", "11:00").expectStatus().isCreated().expectBody()
			.jsonPath("$.status").isEqualTo("PENDING");

		expectError(reserve(memberToken(), "RM-102", date, "10:30", "11:30"), 409, "TIME_ALREADY_BOOKED");
	}

	@ParameterizedTest
	@CsvSource({ "10:00,12:00", "09:30,10:30", "11:30,12:30", "10:30,11:30", "09:00,13:00" })
	@DisplayName("이미 예약된 10:00~12:00과 조금이라도 겹치면 신청할 수 없다")
	void overlapping(String start, String end) {
		reserve(member, "RM-102", date, "10:00", "12:00").expectStatus().isCreated();

		expectError(reserve(member, "RM-102", date, start, end), 409, "TIME_ALREADY_BOOKED");
	}

	@Test
	@DisplayName("바로 앞뒤 시간, 다른 장소, 다른 날짜는 겹치지 않는다")
	void notOverlapping() {
		reserve(member, "RM-101", date, "10:00", "11:00").expectStatus().isCreated();

		reserve(member, "RM-101", date, "09:00", "10:00").expectStatus().isCreated();
		reserve(member, "RM-101", date, "11:00", "12:00").expectStatus().isCreated();
		reserve(member, "RM-102", date, "10:00", "11:00").expectStatus().isCreated();
		reserve(member, "RM-101", unusedDate(), "10:00", "11:00").expectStatus().isCreated();
	}

	@Test
	@DisplayName("조금이라도 겹치는 시간에 여러 명이 동시에 신청해도 하나만 접수된다")
	void concurrentRequests() {
		String other = memberToken();

		List<String> results = inParallel(IntStream.range(0, 8).<Supplier<String>>mapToObj(i -> () -> i % 2 == 0
				? resultOf(reserve(member, "RM-101", date, "10:00", "11:00"))
				: resultOf(reserve(other, "RM-101", date, "10:30", "11:30"))).toList());

		assertThat(results).filteredOn("201"::equals).hasSize(1);
		assertThat(results).filteredOn("409 TIME_ALREADY_BOOKED"::equals).hasSize(7);
	}

	@Test
	@DisplayName("24:00에 끝나는 예약을 할 수 있다")
	void endsAtMidnight() {
		reserve(member, "RM-201", date, "23:00", "24:00").expectStatus().isCreated().expectBody()
			.jsonPath("$.endTime").isEqualTo("24:00");
		reserve(member, "RM-301", date, "23:30", "24:00").expectStatus().isCreated();
	}

	@Test
	@DisplayName("장소의 최대 시간까지만 신청할 수 있다")
	void maxBookingMinutes() {
		expectError(reserve(member, "RM-101", date, "10:00", "12:30"), 400, "BOOKING_TOO_LONG");
		reserve(member, "RM-101", date, "10:00", "12:00").expectStatus().isCreated();
	}

	@Test
	@DisplayName("장소의 운영 시간 안에서만 신청할 수 있다")
	void operatingHours() {
		expectError(reserve(member, "RM-101", date, "07:30", "08:30"), 400, "OUTSIDE_OPERATING_HOURS");
		expectError(reserve(member, "RM-101", date, "19:30", "20:30"), 400, "OUTSIDE_OPERATING_HOURS");
		reserve(member, "RM-101", date, "08:00", "09:00").expectStatus().isCreated();
		reserve(member, "RM-101", date, "19:00", "20:00").expectStatus().isCreated();
	}

	@Test
	@DisplayName("점검 중이거나 없는 장소는 신청할 수 없다")
	void unavailablePlace() {
		expectError(reserve(member, "RM-202", date, "10:00", "11:00"), 409, "PLACE_UNDER_MAINTENANCE");
		expectError(reserve(member, "RM-999", date, "10:00", "11:00"), 404, "PLACE_NOT_FOUND");
	}

	@Test
	@DisplayName("지난 시간은 신청할 수 없다")
	void pastTime() {
		expectError(reserve(member, "RM-201", today().minusDays(1), "10:00", "11:00"), 400, "PAST_TIME");

		// 한국 시간으로 지금이 속한 30분은 이미 시작했다
		LocalDateTime now = LocalDateTime.now(KOREA);
		int slot = (now.getHour() * 60 + now.getMinute()) / 30 * 30;
		expectError(reserve(member, "RM-201", now.toLocalDate(), DayMinute.format(slot), DayMinute.format(slot + 30)),
				400, "PAST_TIME");
	}

	@ParameterizedTest
	@CsvSource({ "11:00,10:00", "10:00,10:00", "24:00,24:00" })
	@DisplayName("종료가 시작보다 늦지 않으면 신청할 수 없다")
	void endNotAfterStart(String start, String end) {
		expectError(reserve(member, "RM-201", date, start, end), 400, "INVALID_TIME_RANGE");
	}

	@ParameterizedTest
	@CsvSource({ "10:15,11:00", "10:00,10:45", "9:00,10:00", "10:00,24:30", "10:00,25:00", "오전,오후" })
	@DisplayName("30분 단위의 시각이 아니면 신청할 수 없다")
	void invalidTime(String start, String end) {
		expectError(reserve(member, "RM-201", date, start, end), 400, "INVALID_INPUT");
	}

	@Test
	@DisplayName("제목은 필수이고 설명은 선택이다")
	void titleRequired() {
		Map<String, String> request = Map.of("placeId", "RM-101", "date", date.toString(), "startTime", "10:00",
				"endTime", "11:00");
		postWithToken("/api/reservations", request, member).expectStatus().isBadRequest().expectBody()
			.jsonPath("$.code").isEqualTo("INVALID_INPUT")
			.jsonPath("$.errors.title").exists();

		reserve(member, "RM-101", date, "10:00", "11:00").expectStatus().isCreated();
	}

	@Test
	@DisplayName("신청할 때 쓴 설명이 저장된다")
	void savesDescription() {
		Map<String, String> request = Map.of("placeId", "RM-101", "date", date.toString(), "startTime", "10:00",
				"endTime", "11:00", "title", "주간 회의", "description", "자료 지참");
		postWithToken("/api/reservations", request, member).expectStatus().isCreated();

		get("/api/reservations/me", member).expectStatus().isOk().expectBody()
			.jsonPath("$[0].description").isEqualTo("자료 지참");
	}

}
