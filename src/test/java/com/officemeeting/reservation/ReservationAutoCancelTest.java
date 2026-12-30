package com.officemeeting.reservation;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.officemeeting.reservation.service.ReservationService;

/** 1분을 기다리지 않으려고 스케줄러가 부르는 메서드를 직접 부르고, 결과는 API로 확인한다. */
class ReservationAutoCancelTest extends ReservationApiTest {

	@Autowired
	private ReservationService reservationService;

	private String member;

	private LocalDate date;

	@BeforeEach
	void setUp() {
		member = memberToken();
		date = unusedDate();
	}

	@Test
	@DisplayName("시작 시각까지 처리되지 않은 신청은 자동 취소되고, 더는 승인할 수 없다")
	void cancelsExpired() {
		Long id = reserved(member, "RM-102", date);
		moveToPast(id);

		reservationService.cancelExpired();

		expectMyStatus("AUTO_CANCELLED");
		expectError(postWithToken("/api/admin/reservations/" + id + "/approve", adminToken()), 409,
				"ALREADY_PROCESSED");
	}

	@Test
	@DisplayName("오늘 신청은 시작 시각이 된 것만 자동 취소된다")
	void cancelsOnlyStartedToday() {
		LocalDateTime now = LocalDateTime.now(KOREA);
		int minute = now.getHour() * 60 + now.getMinute();
		String startsNow = memberToken();
		moveTo(reserved(startsNow, "RM-102", date), now.toLocalDate(), minute);
		// 자정 직전에는 다음 날 0시로 넘긴다
		LocalDateTime later = now.plusMinutes(5);
		moveTo(reserved(member, "RM-102", unusedDate()), later.toLocalDate(),
				later.getHour() * 60 + later.getMinute());
		String startsAtMidnight = memberToken();
		moveTo(reserved(startsAtMidnight, "RM-102", unusedDate()), now.toLocalDate().plusDays(2), 0);

		reservationService.cancelExpired();

		expectMyStatus("PENDING");
		get("/api/reservations/me", startsAtMidnight).expectBody().jsonPath("$[0].status").isEqualTo("PENDING");
		get("/api/reservations/me", startsNow).expectBody().jsonPath("$[0].status").isEqualTo("AUTO_CANCELLED");
	}

	@Test
	@DisplayName("시작 시각이 지나도 확정된 예약은 그대로다")
	void keepsConfirmed() {
		moveToPast(reserved(member, "RM-101", date));

		reservationService.cancelExpired();

		expectMyStatus("CONFIRMED");
	}

	private void expectMyStatus(String status) {
		get("/api/reservations/me", member).expectBody().jsonPath("$[0].status").isEqualTo(status);
	}

	/** 겹침 제약에 걸리지 않게 1분짜리 예약으로 옮긴다. */
	private void moveTo(Long id, LocalDate date, int startMinute) {
		jdbcClient.sql("update reservation set reservation_date = ?, start_minute = ?, end_minute = ? where id = ?")
			.params(date, startMinute, startMinute + 1, id).update();
	}

}
