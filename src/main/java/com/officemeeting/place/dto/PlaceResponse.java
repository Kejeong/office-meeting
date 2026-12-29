package com.officemeeting.place.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

import com.officemeeting.place.entity.Amenity;
import com.officemeeting.place.entity.Place;
import com.officemeeting.place.entity.PlaceStatus;

public record PlaceResponse(String id, String name, String building, int floor, int capacity, List<Amenity> amenities,
		OperatingHours operatingHours, Integer maxBookingMinutes, boolean requiresApproval, PlaceStatus status, String note) {

	public record OperatingHours(@Schema(example = "09:00") String start,
								 @Schema(example = "24:00") String end) {
	}

	public static PlaceResponse from(Place place) {
		return new PlaceResponse(place.getId(), place.getName(), place.getBuilding(), place.getFloor(),
				place.getCapacity(), place.getAmenities().stream().sorted().toList(),
				new OperatingHours(toTime(place.getOpenMinute()), toTime(place.getCloseMinute())),
				place.getMaxBookingMinutes(), place.isRequiresApproval(), place.getStatus(), place.getNote());
	}

	private static String toTime(int minute) {
		return "%02d:%02d".formatted(minute / 60, minute % 60);
	}

}
