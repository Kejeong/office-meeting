package com.officemeeting.reservation.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.officemeeting.global.exception.BusinessException;
import com.officemeeting.global.exception.ErrorCode;
import com.officemeeting.member.entity.Member;
import com.officemeeting.member.entity.MemberRole;
import com.officemeeting.place.entity.Place;
import com.officemeeting.place.entity.PlaceStatus;

/** 예약 규칙 */
final class ReservationRules {

	private ReservationRules() {
	}

	/** 점검 중, 시간 순서, 지난 시간, 운영 시간, 최대 시간 확인 */
	static void checkRequest(Place place, LocalDate date, int startMinute, int endMinute, LocalDateTime now) {
		if (place.getStatus() == PlaceStatus.MAINTENANCE) {
			throw new BusinessException(ErrorCode.PLACE_UNDER_MAINTENANCE);
		}
		if (startMinute >= endMinute) {
			throw new BusinessException(ErrorCode.INVALID_TIME_RANGE);
		}
		if (hasStarted(date, startMinute, now)) {
			throw new BusinessException(ErrorCode.PAST_TIME);
		}
		if (startMinute < place.getOpenMinute() || endMinute > place.getCloseMinute()) {
			throw new BusinessException(ErrorCode.OUTSIDE_OPERATING_HOURS);
		}
		Integer max = place.getMaxBookingMinutes();
		if (max != null && endMinute - startMinute > max) {
			throw new BusinessException(ErrorCode.BOOKING_TOO_LONG, "이 장소는 한 번에 " + max + "분까지 예약할 수 있습니다.");
		}
	}

	static ReservationStatus initialStatus(Place place) {
		return place.isRequiresApproval() ? ReservationStatus.PENDING : ReservationStatus.CONFIRMED;
	}

	static boolean canSeeTitle(Member owner, Member viewer) {
		return viewer.getRole() == MemberRole.ADMIN || viewer.getId().equals(owner.getId());
	}


	/** 승인 대기 중이고 시작 전인 신청만 승인하거나 거절할 수 있다. */
	static void checkDecidable(ReservationStatus status, LocalDate date, int startMinute, LocalDateTime now) {
		if (status != ReservationStatus.PENDING) {
			throw new BusinessException(ErrorCode.ALREADY_PROCESSED);
		}
		checkNotStarted(date, startMinute, now);
	}

	static void checkNotStarted(LocalDate date, int startMinute, LocalDateTime now) {
		if (hasStarted(date, startMinute, now)) {
			throw new BusinessException(ErrorCode.RESERVATION_ALREADY_STARTED);
		}
	}

	private static boolean hasStarted(LocalDate date, int startMinute, LocalDateTime now) {
		return !date.atStartOfDay().plusMinutes(startMinute).isAfter(now);
	}

}
