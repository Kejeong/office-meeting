package com.officemeeting.reservation.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import lombok.RequiredArgsConstructor;

import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.officemeeting.global.exception.BusinessException;
import com.officemeeting.global.exception.ErrorCode;
import com.officemeeting.global.time.DayMinute;
import com.officemeeting.member.entity.Member;
import com.officemeeting.member.service.MemberDeactivatedEvent;
import com.officemeeting.member.service.MemberService;
import com.officemeeting.place.entity.Place;
import com.officemeeting.place.service.PlaceService;
import com.officemeeting.reservation.dto.AdminReservationResponse;
import com.officemeeting.reservation.dto.ReasonRequest;
import com.officemeeting.reservation.dto.ReservationDetailsRequest;
import com.officemeeting.reservation.dto.ReservationRequest;
import com.officemeeting.reservation.dto.ReservationResponse;
import com.officemeeting.reservation.dto.TimetableResponse;
import com.officemeeting.reservation.entity.Reservation;
import com.officemeeting.reservation.entity.ReservationStatus;
import com.officemeeting.reservation.repository.ReservationRepository;

@Service
@RequiredArgsConstructor
public class ReservationService {

	private final ReservationRepository reservationRepository;

	private final PlaceService placeService;

	private final MemberService memberService;

	@Transactional
	public ReservationResponse request(Long memberId, ReservationRequest request) {
		Place place = placeService.getPlace(request.placeId());
		Member member = memberService.getMemberForReservation(memberId);

		Reservation reservation = Reservation.request(place, member, request.date(),
				DayMinute.parse(request.startTime()), DayMinute.parse(request.endTime()), request.title(),
				request.description(), LocalDateTime.now());

		Long id = reservationRepository.insertIfFree(reservation)
			.orElseThrow(() -> new BusinessException(ErrorCode.TIME_ALREADY_BOOKED));

		return ReservationResponse.from(reservationRepository.getReferenceById(id));
	}

	@Transactional(readOnly = true)
	public List<TimetableResponse> getTimetable(String placeId, LocalDate date, Long viewerId) {
		Place place = placeService.getPlace(placeId);
		Member viewer = memberService.getMember(viewerId);

		return reservationRepository.findTimetable(place.getId(), date)
				.stream()
				.map(reservation -> TimetableResponse.of(reservation, viewer))
				.toList();
	}

	@Transactional(readOnly = true)
	public List<ReservationResponse> getMine(Long memberId) {
		return reservationRepository.findByMemberIdOrderByDateDescStartMinuteDesc(memberId)
				.stream()
			    .map(ReservationResponse::from)
				.toList();
	}

	@Transactional
	public ReservationResponse cancel(Long id, Long memberId) {
		Reservation reservation = getMineForUpdate(id, memberId);
		reservation.cancel(LocalDateTime.now());
		return ReservationResponse.from(reservation);
	}

	@Transactional
	public ReservationResponse editDetails(Long id, Long memberId, ReservationDetailsRequest request) {
		Reservation reservation = getMineForUpdate(id, memberId);
		reservation.editDetails(request.title(), request.description(), LocalDateTime.now());
		return ReservationResponse.from(reservation);
	}

	@Transactional(readOnly = true)
	public List<AdminReservationResponse> getPending() {
		return reservationRepository.findByStatusOrderByDateAscStartMinuteAscIdAsc(ReservationStatus.PENDING)
				.stream()
				.map(AdminReservationResponse::from)
				.toList();
	}

	@Transactional
	public AdminReservationResponse approve(Long id) {
		Reservation reservation = getForUpdate(id);
		reservation.approve(LocalDateTime.now());
		return AdminReservationResponse.from(reservation);
	}

	@Transactional
	public AdminReservationResponse reject(Long id, ReasonRequest request) {
		Reservation reservation = getForUpdate(id);
		reservation.reject(request.reason(), LocalDateTime.now());
		return AdminReservationResponse.from(reservation);
	}

	@Transactional
	public AdminReservationResponse cancelByAdmin(Long id, ReasonRequest request) {
		Reservation reservation = getForUpdate(id);
		reservation.cancelByAdmin(request.reason(), LocalDateTime.now());
		return AdminReservationResponse.from(reservation);
	}

	/** 시작 시각까지 처리되지 않은 신청을 1분마다 자동 취소한다. */
	@Scheduled(cron = "${app.reservation.auto-cancel-cron}")
	@Transactional
	public void cancelExpired() {
		LocalDateTime now = LocalDateTime.now();
		reservationRepository.cancelExpired(now.toLocalDate(), now.getHour() * 60 + now.getMinute());
	}

	/** 계정 비활성화와 같은 트랜잭션에서 실행되어, 둘 다 저장되거나 둘 다 취소된다. */
	@EventListener
	@Transactional
	public void cancelUpcoming(MemberDeactivatedEvent event) {
		LocalDateTime now = LocalDateTime.now();
		reservationRepository.cancelUpcomingOf(event.memberId(), now.toLocalDate(),
				now.getHour() * 60 + now.getMinute());
	}

	private Reservation getMineForUpdate(Long id, Long memberId) {
		return reservationRepository.findByIdAndMemberIdForUpdate(id, memberId)
			.orElseThrow(() -> new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));
	}

	private Reservation getForUpdate(Long id) {
		return reservationRepository.findByIdForUpdate(id)
			.orElseThrow(() -> new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));
	}

}
