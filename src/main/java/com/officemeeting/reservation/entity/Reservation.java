package com.officemeeting.reservation.entity;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import com.officemeeting.member.entity.Member;
import com.officemeeting.place.entity.Place;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Reservation {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	private Place place;

	@ManyToOne(fetch = FetchType.LAZY)
	private Member member;

	@Column(name = "reservation_date")
	private LocalDate date;

	private int startMinute;

	private int endMinute;

	private String title;

	private String description;

	@Enumerated(EnumType.STRING)
	private ReservationStatus status;

	private String reason;

	private Instant createdAt;

	private Reservation(Place place, Member member, LocalDate date, int startMinute, int endMinute, String title, String description) {
		this.place = place;
		this.member = member;
		this.date = date;
		this.startMinute = startMinute;
		this.endMinute = endMinute;
		this.title = title;
		this.description = description;
		this.status = ReservationRules.initialStatus(place);
		this.createdAt = Instant.now();
	}

	public static Reservation request(Place place, Member member, LocalDate date, int startMinute, int endMinute,
			String title, String description, LocalDateTime now) {
		ReservationRules.checkRequest(place, date, startMinute, endMinute, now);
		return new Reservation(place, member, date, startMinute, endMinute, title, description);
	}

	public boolean isDetailVisibleTo(Member viewer) {
		return ReservationRules.canSeeDetail(member, viewer);
	}

	public void approve(LocalDateTime now) {
		ReservationRules.checkDecidable(status, date, startMinute, now);
		this.status = ReservationStatus.CONFIRMED;
	}

	public void reject(String reason, LocalDateTime now) {
		ReservationRules.checkDecidable(status, date, startMinute, now);
		this.status = ReservationStatus.REJECTED;
		this.reason = reason;
	}

	public void cancel(LocalDateTime now) {
		ReservationRules.checkChangeableByOwner(status, date, startMinute, now);
		this.status = ReservationStatus.CANCELLED;
	}

	public void cancelByAdmin(String reason, LocalDateTime now) {
		ReservationRules.checkCancellableByAdmin(status, date, endMinute, now);
		this.status = ReservationStatus.CANCELLED_BY_ADMIN;
		this.reason = reason;
	}

	public void editDetails(String title, String description, LocalDateTime now) {
		ReservationRules.checkChangeableByOwner(status, date, startMinute, now);
		this.title = title;
		this.description = description;
	}

}
