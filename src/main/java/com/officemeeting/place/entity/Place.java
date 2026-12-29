package com.officemeeting.place.entity;

import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Place {

	@Id
	private String id;

	private String name;

	private String building;

	private int floor;

	private int capacity;

	@ElementCollection
	@CollectionTable(name = "place_amenity", joinColumns = @JoinColumn(name = "place_id"))
	@Column(name = "amenity")
	@Enumerated(EnumType.STRING)
	private Set<Amenity> amenities;

	private int openMinute;

	private int closeMinute;

	/** 한 번에 예약할 수 있는 최대 시간. null이면 그날 안에서 제한이 없다. */
	private Integer maxBookingMinutes;

	private boolean requiresApproval;

	@Enumerated(EnumType.STRING)
	private PlaceStatus status;

	private String note;

}
