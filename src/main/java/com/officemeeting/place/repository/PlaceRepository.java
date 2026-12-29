package com.officemeeting.place.repository;

import java.util.List;
import java.util.Set;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.officemeeting.place.entity.Amenity;
import com.officemeeting.place.entity.Place;

public interface PlaceRepository extends JpaRepository<Place, String> {

	@EntityGraph(attributePaths = "amenities")
	@Query("""
			select p from Place p
			where (:building is null or p.building = :building)
			and (:minCapacity is null or p.capacity >= :minCapacity)
			and (select count(a) from Place q join q.amenities a where q = p and a in :amenities) = :amenityCount
			order by p.id
			""")
	List<Place> search(String building, Integer minCapacity, Set<Amenity> amenities, int amenityCount);
}
