package com.officemeeting.reservation.dto;

import com.officemeeting.global.time.DayMinute;
import com.officemeeting.member.entity.Member;
import com.officemeeting.reservation.entity.Reservation;
import com.officemeeting.reservation.entity.ReservationStatus;

/** 회의 제목은 본인과 관리자에게만 보이고, 다른 구성원에게는 null이다. */
public record TimetableResponse(String memberName, String startTime, String endTime, ReservationStatus status,
		String title) {

	public static TimetableResponse of(Reservation reservation, Member viewer) {
		return new TimetableResponse(reservation.getMember().getName(),
				DayMinute.format(reservation.getStartMinute()), DayMinute.format(reservation.getEndMinute()),
				reservation.getStatus(), reservation.isTitleVisibleTo(viewer) ? reservation.getTitle() : null);
	}

}
