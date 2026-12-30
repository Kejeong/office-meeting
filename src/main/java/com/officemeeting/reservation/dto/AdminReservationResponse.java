package com.officemeeting.reservation.dto;

import java.time.LocalDate;

import com.officemeeting.global.time.DayMinute;
import com.officemeeting.reservation.entity.Reservation;
import com.officemeeting.reservation.entity.ReservationStatus;

public record AdminReservationResponse(Long id, String memberName, String placeId, String placeName, LocalDate date,
		String startTime, String endTime, String title, String description, ReservationStatus status, String reason) {

	public static AdminReservationResponse from(Reservation reservation) {
		return new AdminReservationResponse(reservation.getId(), reservation.getMember().getName(),
				reservation.getPlace().getId(), reservation.getPlace().getName(), reservation.getDate(),
				DayMinute.format(reservation.getStartMinute()), DayMinute.format(reservation.getEndMinute()),
				reservation.getTitle(), reservation.getDescription(), reservation.getStatus(),
				reservation.getReason());
	}

}
