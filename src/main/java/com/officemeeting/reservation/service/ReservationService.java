package com.officemeeting.reservation.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.officemeeting.global.exception.BusinessException;
import com.officemeeting.global.exception.ErrorCode;
import com.officemeeting.global.time.DayMinute;
import com.officemeeting.member.entity.Member;
import com.officemeeting.member.service.MemberService;
import com.officemeeting.place.entity.Place;
import com.officemeeting.place.service.PlaceService;
import com.officemeeting.reservation.dto.ReservationDetailsRequest;
import com.officemeeting.reservation.dto.ReservationRequest;
import com.officemeeting.reservation.dto.ReservationResponse;
import com.officemeeting.reservation.dto.TimetableResponse;
import com.officemeeting.reservation.entity.Reservation;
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
		Member member = memberService.getMember(memberId);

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

		return reservationRepository.findByPlaceIdAndDateOrderByStartMinute(place.getId(), date)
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
	public ReservationResponse editDetails(Long id, Long memberId, ReservationDetailsRequest request) {
		Reservation reservation = reservationRepository.findByIdAndMemberId(id, memberId)
			.orElseThrow(() -> new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));
		reservation.editDetails(request.title(), request.description(), LocalDateTime.now());
		return ReservationResponse.from(reservation);
	}

}
