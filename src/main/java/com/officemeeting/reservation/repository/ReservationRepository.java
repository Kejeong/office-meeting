package com.officemeeting.reservation.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.officemeeting.reservation.entity.Reservation;
import com.officemeeting.reservation.entity.ReservationStatus;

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
	@Query("""
			select r from Reservation r
			where r.place.id = :placeId and r.date = :date and r.status in (PENDING, CONFIRMED)
			order by r.startMinute
			""")
	List<Reservation> findTimetable(String placeId, LocalDate date);

	@EntityGraph(attributePaths = "place")
	List<Reservation> findByMemberIdOrderByDateDescStartMinuteDesc(Long memberId);

	@EntityGraph(attributePaths = { "place", "member" })
	List<Reservation> findByStatusOrderByDateAscStartMinuteAscIdAsc(ReservationStatus status);

	/** 시작했는지 판단하는 조건은 ReservationRules.hasPassed와 같아야 한다. cancelUpcomingOf도 같다. */
	@Modifying
	@Query("""
			update Reservation r set r.status = AUTO_CANCELLED
			where r.status = PENDING and (r.date < :today or r.date = :today and r.startMinute <= :nowMinute)
			""")
	void cancelExpired(LocalDate today, int nowMinute);

	@Modifying
	@Query("""
			update Reservation r set r.status = AUTO_CANCELLED
			where r.member.id = :memberId and r.status in (PENDING, CONFIRMED)
				and (r.date > :today or r.date = :today and r.startMinute > :nowMinute)
			""")
	void cancelUpcomingOf(Long memberId, LocalDate today, int nowMinute);

	/** 승인, 거절, 취소, 제목 수정이 동시에 들어와도 하나씩 차례로 처리되게 한다. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from Reservation r where r.id = :id")
	Optional<Reservation> findByIdForUpdate(Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from Reservation r where r.id = :id and r.member.id = :memberId")
	Optional<Reservation> findByIdAndMemberIdForUpdate(Long id, Long memberId);

}
