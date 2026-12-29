package com.officemeeting.reservation.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.officemeeting.reservation.entity.Reservation;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

	/**
	 * 시간이 겹치는 예약이 없을 때만 저장하고 id를 돌려준다. 겹치는지는 DB 제약(ex_reservation_time)이 판단한다.
	 */
	@Query(nativeQuery = true, value = """
			insert into reservation (place_id, member_id, reservation_date, start_minute, end_minute, title,
				description, status, created_at)
			values (:#{#r.place.id}, :#{#r.member.id}, :#{#r.date}, :#{#r.startMinute}, :#{#r.endMinute}, :#{#r.title},
				cast(:#{#r.description} as varchar), :#{#r.status.name()}, :#{#r.createdAt})
			on conflict on constraint ex_reservation_time do nothing
			returning id
			""")
	Optional<Long> insertIfFree(@Param("r") Reservation reservation);

	@EntityGraph(attributePaths = "member")
	List<Reservation> findByPlaceIdAndDateOrderByStartMinute(String placeId, LocalDate date);

	@EntityGraph(attributePaths = "place")
	List<Reservation> findByMemberIdOrderByDateDescStartMinuteDesc(Long memberId);

	Optional<Reservation> findByIdAndMemberId(Long id, Long memberId);

}
