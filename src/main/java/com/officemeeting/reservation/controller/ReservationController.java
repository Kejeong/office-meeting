package com.officemeeting.reservation.controller;

import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import com.officemeeting.reservation.dto.ReservationDetailsRequest;
import com.officemeeting.reservation.dto.ReservationRequest;
import com.officemeeting.reservation.dto.ReservationResponse;
import com.officemeeting.reservation.dto.TimetableResponse;
import com.officemeeting.reservation.service.ReservationService;

@Tag(name = "예약")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReservationController {

	private final ReservationService reservationService;

	@Operation(summary = "예약 신청", description = "승인이 필요 없는 장소는 바로 확정(CONFIRMED)되고, 필요한 장소는 승인 대기(PENDING)가 된다. 하루가 끝나는 시각은 24:00으로 쓴다.")
	@ApiResponse(responseCode = "400", description = "INVALID_TIME_RANGE: 종료가 시작보다 늦지 않음, PAST_TIME: 지난 시간, OUTSIDE_OPERATING_HOURS: 운영 시간이 아님, BOOKING_TOO_LONG: 최대 시간을 넘음")
	@ApiResponse(responseCode = "403", description = "MEMBER_DEACTIVATED: 신청하는 사이 비활성화된 계정")
	@ApiResponse(responseCode = "404", description = "PLACE_NOT_FOUND: 없는 장소")
	@ApiResponse(responseCode = "409", description = "TIME_ALREADY_BOOKED: 이미 예약된 시간, PLACE_UNDER_MAINTENANCE: 점검 중인 장소")
	@PostMapping("/reservations")
	@ResponseStatus(HttpStatus.CREATED)
	public ReservationResponse request(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ReservationRequest request) {
		return reservationService.request(memberId(jwt), request);
	}

	@Operation(summary = "장소 시간표", description = "그 날짜의 예약을 시간 순서로 보여주고 예약 번호와 회의 제목은 본인과 관리자에게만 보인다.")
	@ApiResponse(responseCode = "404", description = "PLACE_NOT_FOUND: 없는 장소")
	@GetMapping("/places/{placeId}/reservations")
	public List<TimetableResponse> getTimetable(@PathVariable String placeId, @RequestParam LocalDate date, @AuthenticationPrincipal Jwt jwt) {
		return reservationService.getTimetable(placeId, date, memberId(jwt));
	}

	@Operation(summary = "내 예약", description = "최근 날짜부터 보여준다.")
	@GetMapping("/reservations/me")
	public List<ReservationResponse> getMine(@AuthenticationPrincipal Jwt jwt) {
		return reservationService.getMine(memberId(jwt));
	}

	@Operation(summary = "내 예약 취소", description = "시작 전까지 취소할 수 있다.")
	@ApiResponse(responseCode = "404", description = "RESERVATION_NOT_FOUND: 예약이 없거나 본인의 것이 아닌 예약")
	@ApiResponse(responseCode = "409", description = "RESERVATION_ALREADY_STARTED: 이미 시작한 예약, RESERVATION_CLOSED: 이미 거절되거나 취소된 예약")
	@PostMapping("/reservations/{id}/cancel")
	public ReservationResponse cancel(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
		return reservationService.cancel(id, memberId(jwt));
	}

	@Operation(summary = "회의 제목과 설명 수정", description = "예약시작 전까지 변경할 수 있다.")
	@ApiResponse(responseCode = "404", description = "RESERVATION_NOT_FOUND: 예약이 없거나 본인의 것이 아닌 예약")
	@ApiResponse(responseCode = "409", description = "RESERVATION_ALREADY_STARTED: 이미 시작한 예약, RESERVATION_CLOSED: 이미 거절되거나 취소된 예약")
	@PutMapping("/reservations/{id}")
	public ReservationResponse editDetails(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ReservationDetailsRequest request) {
		return reservationService.editDetails(id, memberId(jwt), request);
	}

	private static Long memberId(Jwt jwt) {
		return Long.valueOf(jwt.getSubject());
	}

}
