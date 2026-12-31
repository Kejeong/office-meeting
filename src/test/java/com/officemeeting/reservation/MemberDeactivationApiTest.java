package com.officemeeting.reservation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.officemeeting.member.dto.MemberResponse;

class MemberDeactivationApiTest extends ReservationApiTest {

	private String admin;

	private String email;

	private Long memberId;

	private String member;

	private LocalDate date;

	@BeforeEach
	void setUp() {
		admin = adminToken();
		email = newEmail();
		memberId = signUpPending(email);
		postWithToken("/api/admin/members/" + memberId + "/approve", admin).expectStatus().isOk();
		member = loginToken(email, PASSWORD);
		date = unusedDate();
	}

	@Test
	@DisplayName("비활성화하면 로그인할 수 없고, 이미 받은 토큰도 바로 막히고, 같은 이메일로 다시 가입할 수 없다")
	void blocksAccount() {
		deactivate(memberId, admin).expectStatus().isOk().expectBody().jsonPath("$.status").isEqualTo("DEACTIVATED");

		expectError(login(email, PASSWORD), 403, "MEMBER_DEACTIVATED");
		expectError(get("/api/reservations/me", member), 401, "LOGIN_REQUIRED");
		expectError(signUp(email, PASSWORD, "김구성"), 409, "DUPLICATE_EMAIL");
	}

	@Test
	@DisplayName("비활성화하면 시작하지 않은 신청과 예약이 자동 취소되고, 그 시간은 다른 사람이 예약할 수 있다")
	void cancelsUpcomingReservations() {
		Long pending = reserved(member, "RM-102", date);
		Long confirmed = reserved(member, "RM-101", date);

		deactivate(memberId, admin).expectStatus().isOk();

		assertThat(statusOfReservation(pending)).isEqualTo("AUTO_CANCELLED");
		assertThat(statusOfReservation(confirmed)).isEqualTo("AUTO_CANCELLED");
		String other = memberToken();
		reserve(other, "RM-102", date, "10:00", "11:00").expectStatus().isCreated();
		reserve(other, "RM-101", date, "10:00", "11:00").expectStatus().isCreated();
	}

	@Test
	@DisplayName("이미 시작한 예약, 본인이 취소한 예약, 다른 사람의 예약은 그대로다")
	void keepsOtherReservations() {
		Long started = reserved(member, "RM-101", date);
		moveToPast(started);
		Long cancelled = reserved(member, "RM-101", date);
		postWithToken("/api/reservations/" + cancelled + "/cancel", member).expectStatus().isOk();
		Long others = reserved(memberToken(), "RM-101", date);

		deactivate(memberId, admin).expectStatus().isOk();

		assertThat(statusOfReservation(started)).isEqualTo("CONFIRMED");
		assertThat(statusOfReservation(cancelled)).isEqualTo("CANCELLED");
		assertThat(statusOfReservation(others)).isEqualTo("CONFIRMED");
	}

	@Test
	@DisplayName("오늘 예약은 아직 시작하지 않은 것만 취소된다")
	void cancelsOnlyNotStartedToday() {
		LocalDateTime now = LocalDateTime.now(KOREA);
		Long startsNow = reservedAt(now);
		// 자정 직전에는 다음 날 0시로 넘어간다
		Long startsLater = reservedAt(now.plusMinutes(5));

		deactivate(memberId, admin).expectStatus().isOk();

		assertThat(statusOfReservation(startsNow)).isEqualTo("CONFIRMED");
		assertThat(statusOfReservation(startsLater)).isEqualTo("AUTO_CANCELLED");
	}

	@Test
	@DisplayName("예약 신청과 비활성화가 동시에 들어와도 비활성화된 사람의 예약은 남지 않는다")
	void concurrentReserveAndDeactivate() {
		List<Supplier<Integer>> requests = new ArrayList<>();
		for (int i = 0; i < 8; i++) {
			LocalDate day = unusedDate();
			requests.add(() -> statusOf(reserve(member, "RM-101", day, "10:00", "11:00")));
		}
		requests.add(() -> statusOf(deactivate(memberId, admin)));

		List<Integer> statuses = inParallel(requests);

		assertThat(statuses.getLast()).isEqualTo(200);
		assertThat(statuses.subList(0, 8)).allMatch(status -> List.of(201, 401, 403).contains(status));
		assertThat(jdbcClient.sql("""
				select count(*) from reservation where member_id = ? and status in ('PENDING', 'CONFIRMED')
				""").param(memberId).query(Integer.class).single()).isZero();
	}

	@Test
	@DisplayName("승인된 구성원만 비활성화할 수 있다")
	void onlyApproved() {
		expectError(deactivate(signUpPending(newEmail()), admin), 409, "MEMBER_NOT_APPROVED");
		expectError(deactivate(999999999L, admin), 404, "MEMBER_NOT_FOUND");

		deactivate(memberId, admin).expectStatus().isOk();
		expectError(deactivate(memberId, admin), 409, "MEMBER_NOT_APPROVED");
	}

	@Test
	@DisplayName("구성원은 계정을 비활성화할 수 없다")
	void memberCannotDeactivate() {
		expectError(deactivate(memberId, member), 403, "ACCESS_DENIED");
	}

	private RestTestClient.ResponseSpec deactivate(Long id, String token) {
		return postWithToken("/api/admin/members/" + id + "/deactivate", token);
	}

	private Long signUpPending(String email) {
		return signUp(email, PASSWORD, "김구성").expectBody(MemberResponse.class).returnResult().getResponseBody().id();
	}

	/** 30분 단위가 아닌 시각은 API로 신청할 수 없어 1분짜리 예약으로 옮긴다. 오늘 날짜의 RM-101은 다른 테스트가 쓴다. */
	private Long reservedAt(LocalDateTime start) {
		Long id = reserved(member, "RM-301", unusedDate());
		int minute = start.getHour() * 60 + start.getMinute();
		jdbcClient.sql("update reservation set reservation_date = ?, start_minute = ?, end_minute = ? where id = ?")
			.params(start.toLocalDate(), minute, minute + 1, id).update();
		return id;
	}

	/** 비활성화된 사람은 내 예약을 볼 수 없어 상태를 직접 확인한다. */
	private String statusOfReservation(Long id) {
		return jdbcClient.sql("select status from reservation where id = ?").param(id).query(String.class).single();
	}

}
