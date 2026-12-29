package com.officemeeting.reservation;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.test.web.servlet.client.RestTestClient;

import com.officemeeting.support.ApiTest;

abstract class ReservationApiTest extends ApiTest {

	protected static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

	private static final AtomicInteger DAYS = new AtomicInteger();

	protected static LocalDate today() {
		return LocalDate.now(KOREA);
	}

	/** 테스트끼리 예약 시간이 겹치지 않게 매번 다른 날짜를 쓴다. */
	protected static LocalDate unusedDate() {
		return today().plusDays(DAYS.incrementAndGet());
	}

	protected RestTestClient.ResponseSpec reserve(String token, String placeId, LocalDate date, String start,
			String end) {
		return postWithToken("/api/reservations", Map.of("placeId", placeId, "date", date.toString(), "startTime",
				start, "endTime", end, "title", "주간 회의"), token);
	}

	protected static String resultOf(RestTestClient.ResponseSpec response) {
		var result = response.expectBody(Map.class).returnResult();
		Object code = result.getResponseBody().get("code");
		return result.getStatus().value() + (code == null ? "" : " " + code);
	}

}
