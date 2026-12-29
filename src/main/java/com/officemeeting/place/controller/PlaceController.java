package com.officemeeting.place.controller;

import java.util.List;
import java.util.Set;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.officemeeting.place.dto.PlaceResponse;
import com.officemeeting.place.entity.Amenity;
import com.officemeeting.place.service.PlaceService;

@Tag(name = "장소")
@RestController
@RequestMapping("/api/places")
@RequiredArgsConstructor
public class PlaceController {

	private final PlaceService placeService;

	@Operation(summary = "장소 목록과 검색", description = "넣은 조건에 모두 맞는 장소만 보여준다. 조건이 없으면 전부 보여준다.")
	@GetMapping
	public List<PlaceResponse> search(
			@Parameter(description = "건물 이름", example = "본관") @RequestParam(required = false) String building,
			@Parameter(description = "최소 인원", example = "8") @RequestParam(required = false) Integer minCapacity,
			@Parameter(description = "필요한 장비. 여러 개면 모두 갖춘 장소만 나온다") @RequestParam(defaultValue = "")
				Set<Amenity> amenities) {
		return placeService.search(building, minCapacity, amenities);
	}

	@Operation(summary = "장소 상세")
	@ApiResponse(responseCode = "404", description = "PLACE_NOT_FOUND: 없는 장소")
	@GetMapping("/{id}")
	public PlaceResponse get(@PathVariable String id) {
		return placeService.get(id);
	}

}
