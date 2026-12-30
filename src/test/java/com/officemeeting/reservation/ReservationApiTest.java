package com.officemeeting.reservation;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.officemeeting.reservation.dto.ReservationResponse;
import com.officemeeting.support.ApiTest;

abstract class ReservationApiTest extends ApiTest {

	protected static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

	@Autowired
	protected JdbcClient jdbcClient;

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

	/** 10:00~11:00을 신청하고 예약 id를 받는다. */
	protected Long reserved(String token, String placeId, LocalDate date) {
		return idOf(reserve(token, placeId, date, "10:00", "11:00"));
	}

	protected static Long idOf(RestTestClient.ResponseSpec response) {
		return response.expectStatus().isCreated().expectBody(ReservationResponse.class).returnResult()
			.getResponseBody().id();
	}

	protected RestTestClient.ResponseSpec edit(Long id, String title, String description, String token) {
		Map<String, String> body = new HashMap<>();
		body.put("title", title);
		body.put("description", description);
		return client.put().uri("/api/reservations/" + id).headers(headers -> headers.setBearerAuth(token))
			.body(body).exchange();
	}

	/** 지난 예약은 API로 만들 수 없어 날짜만 직접 바꾼다. */
	protected void moveToPast(Long id) {
		jdbcClient.sql("update reservation set reservation_date = reservation_date - interval '1 year' where id = ?")
			.param(id).update();
	}

	protected static String resultOf(RestTestClient.ResponseSpec response) {
		var result = response.expectBody(Map.class).returnResult();
		Object code = result.getResponseBody().get("code");
		return result.getStatus().value() + (code == null ? "" : " " + code);
	}

}
