package com.officemeeting.place.service;

import java.util.List;
import java.util.Set;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.officemeeting.global.exception.BusinessException;
import com.officemeeting.global.exception.ErrorCode;
import com.officemeeting.place.dto.PlaceResponse;
import com.officemeeting.place.entity.Amenity;
import com.officemeeting.place.entity.Place;
import com.officemeeting.place.repository.PlaceRepository;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlaceService {

	private final PlaceRepository placeRepository;

	public List<PlaceResponse> search(String building, Integer minCapacity, Set<Amenity> amenities) {
		amenities.remove(null);
		return placeRepository
			.search(StringUtils.hasText(building) ? building : null, minCapacity, amenities, amenities.size())
			.stream().map(PlaceResponse::from).toList();
	}

	public PlaceResponse get(String id) {
		return PlaceResponse.from(getPlace(id));
	}

	/** 다른 도메인의 service가 같은 트랜잭션 안에서 쓴다. */
	public Place getPlace(String id) {
		return placeRepository.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.PLACE_NOT_FOUND));
	}

}
