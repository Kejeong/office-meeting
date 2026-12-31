package com.officemeeting.member.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.officemeeting.member.entity.Member;
import com.officemeeting.member.entity.MemberRole;
import com.officemeeting.member.entity.MemberStatus;

public interface MemberRepository extends JpaRepository<Member, Long> {

	Optional<Member> findByEmail(String email);

	/** 관리자 두 명이 같은 가입을 동시에 처리하거나 그 사이에 다시 가입해도 하나씩 차례로 처리되게 한다. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select m from Member m where m.id = :id")
	Optional<Member> findByIdForUpdate(Long id);

	@Lock(LockModeType.PESSIMISTIC_READ)
	@Query("select m from Member m where m.id = :id")
	Optional<Member> findByIdForShare(Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select m from Member m where m.email = :email")
	Optional<Member> findByEmailForUpdate(String email);

	/** 관리자 두 명이 서로를 동시에 해제해도 한 명은 남도록 관리자 전체를 id 순서로 잠근다. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select m from Member m where m.role = ADMIN and m.status = APPROVED order by m.id")
	List<Member> findAdminsForUpdate();

	List<Member> findByStatusOrderByCreatedAt(MemberStatus status);

	boolean existsByRole(MemberRole role);

}
