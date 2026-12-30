package com.officemeeting.reservation.dto;

import java.time.LocalDate;

import com.officemeeting.global.time.DayMinute;
import com.officemeeting.reservation.entity.Reservation;
import com.officemeeting.reservation.entity.ReservationStatus;

public record ReservationResponse(Long id, String placeId, String placeName, LocalDate date, String startTime,
		String endTime, String title, String description, ReservationStatus status, String reason) {

	public static ReservationResponse from(Reservation reservation) {
		return new ReservationResponse(reservation.getId(), reservation.getPlace().getId(),
				reservation.getPlace().getName(), reservation.getDate(),
				DayMinute.format(reservation.getStartMinute()), DayMinute.format(reservation.getEndMinute()),
				reservation.getTitle(), reservation.getDescription(), reservation.getStatus(),
				reservation.getReason());
	}

}
