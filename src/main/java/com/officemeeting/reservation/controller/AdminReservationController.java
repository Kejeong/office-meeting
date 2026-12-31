package com.officemeeting.reservation.controller;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.officemeeting.reservation.dto.AdminReservationResponse;
import com.officemeeting.reservation.dto.ReasonRequest;
import com.officemeeting.reservation.service.ReservationService;

@Tag(name = "관리자: 예약 처리", description = "관리자만 사용할 수 있다.")
@RestController
@RequestMapping("/api/admin/reservations")
@RequiredArgsConstructor
public class AdminReservationController {

	private final ReservationService reservationService;

	@Operation(summary = "승인 대기 목록", description = "예약 시작이 가까운 순서로 보여준다.")
	@GetMapping
	public List<AdminReservationResponse> getPending() {
		return reservationService.getPending();
	}

	@Operation(summary = "예약 승인")
	@ApiResponse(responseCode = "404", description = "RESERVATION_NOT_FOUND: 없는 예약")
	@ApiResponse(responseCode = "409", description = "ALREADY_PROCESSED: 이미 처리한 신청, RESERVATION_ALREADY_STARTED: 시작 시각이 지난 신청")
	@PostMapping("/{id}/approve")
	public AdminReservationResponse approve(@PathVariable Long id) {
		return reservationService.approve(id);
	}

	@Operation(summary = "예약 거절", description = "신청한 사람은 내 예약에서 사유를 볼 수 있다.")
	@ApiResponse(responseCode = "404", description = "RESERVATION_NOT_FOUND: 없는 예약")
	@ApiResponse(responseCode = "409", description = "ALREADY_PROCESSED: 이미 처리한 신청, RESERVATION_ALREADY_STARTED: 시작 시각이 지난 신청")
	@PostMapping("/{id}/reject")
	public AdminReservationResponse reject(@PathVariable Long id, @Valid @RequestBody ReasonRequest request) {
		return reservationService.reject(id, request);
	}

	@Operation(summary = "확정된 예약 취소", description = "예약이 끝나기 전까지 취소할 수 있다. 신청한 사람은 내 예약에서 사유를 볼 수 있다.")
	@ApiResponse(responseCode = "404", description = "RESERVATION_NOT_FOUND: 없는 예약")
	@ApiResponse(responseCode = "409", description = "RESERVATION_NOT_CONFIRMED: 확정된 예약이 아님, RESERVATION_ALREADY_ENDED: 이미 끝난 예약")
	@PostMapping("/{id}/cancel")
	public AdminReservationResponse cancel(@PathVariable Long id, @Valid @RequestBody ReasonRequest request) {
		return reservationService.cancelByAdmin(id, request);
	}

}
