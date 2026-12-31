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
		if (hasPassed(date, startMinute, now)) {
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

	static boolean canSeeDetail(Member owner, Member viewer) {
		return viewer.getRole() == MemberRole.ADMIN || viewer.getId().equals(owner.getId());
	}


	/** 승인 대기 중이고 시작 전인 신청만 승인하거나 거절할 수 있다. */
	static void checkDecidable(ReservationStatus status, LocalDate date, int startMinute, LocalDateTime now) {
		if (status != ReservationStatus.PENDING) {
			throw new BusinessException(ErrorCode.ALREADY_PROCESSED);
		}
		checkNotStarted(date, startMinute, now);
	}

	/** 본인은 시작 전까지 승인 대기나 확정 예약만 취소하거나 수정할 수 있다. */
	static void checkChangeableByOwner(ReservationStatus status, LocalDate date, int startMinute, LocalDateTime now) {
		if (status != ReservationStatus.PENDING && status != ReservationStatus.CONFIRMED) {
			throw new BusinessException(ErrorCode.RESERVATION_CLOSED);
		}
		checkNotStarted(date, startMinute, now);
	}

	/** 관리자는 확정된 예약만 취소할 수 있다. 승인 대기 신청은 거절로 처리한다. */
	static void checkCancellableByAdmin(ReservationStatus status, LocalDate date, int endMinute, LocalDateTime now) {
		if (status != ReservationStatus.CONFIRMED) {
			throw new BusinessException(ErrorCode.RESERVATION_NOT_CONFIRMED);
		}
		if (hasPassed(date, endMinute, now)) {
			throw new BusinessException(ErrorCode.RESERVATION_ALREADY_ENDED);
		}
	}

	private static void checkNotStarted(LocalDate date, int startMinute, LocalDateTime now) {
		if (hasPassed(date, startMinute, now)) {
			throw new BusinessException(ErrorCode.RESERVATION_ALREADY_STARTED);
		}
	}

	private static boolean hasPassed(LocalDate date, int minute, LocalDateTime now) {
		return !date.atStartOfDay().plusMinutes(minute).isAfter(now);
	}

}
