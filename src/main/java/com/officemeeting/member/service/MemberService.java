package com.officemeeting.member.service;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.officemeeting.global.exception.BusinessException;
import com.officemeeting.global.exception.ErrorCode;
import com.officemeeting.member.dto.MemberResponse;
import com.officemeeting.member.dto.PasswordChangeRequest;
import com.officemeeting.member.dto.SignUpRequest;
import com.officemeeting.member.dto.TemporaryPasswordResponse;
import com.officemeeting.member.entity.Member;
import com.officemeeting.member.entity.MemberRole;
import com.officemeeting.member.entity.MemberStatus;
import com.officemeeting.member.repository.MemberRepository;

@Service
public class MemberService {

	private static final int BCRYPT_MAX_BYTES = 72;

	private static final int TEMPORARY_PASSWORD_LENGTH = 12;

	private static final String TEMPORARY_PASSWORD_CHARACTERS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";

	private final MemberRepository memberRepository;

	private final PasswordEncoder passwordEncoder;

	private final ApplicationEventPublisher eventPublisher;

	private final String emailDomain;

	public MemberService(MemberRepository memberRepository, PasswordEncoder passwordEncoder,
			ApplicationEventPublisher eventPublisher, @Value("${app.member.email-domain}") String emailDomain) {
		this.memberRepository = memberRepository;
		this.passwordEncoder = passwordEncoder;
		this.eventPublisher = eventPublisher;
		this.emailDomain = emailDomain;
	}

	@Transactional
	public MemberResponse signUp(SignUpRequest request) {
		String email = Member.normalizeEmail(request.email());
		if (!email.endsWith("@" + emailDomain)) {
			throw new BusinessException(ErrorCode.NOT_COMPANY_EMAIL);
		}
		String passwordHash = encode(request.password());
		Optional<Member> existing = memberRepository.findByEmailForUpdate(email);

		// 거절된 이메일만 다시 신청할 수 있고, 그 외에는 signUpAgain이 중복 오류를 던진다
		if (existing.isPresent()) {
			existing.get().signUpAgain(passwordHash, request.name());
			return MemberResponse.from(existing.get());
		}
		// 같은 이메일의 가입이 동시에 들어오면 DB의 유니크 제약에 걸리고, GlobalExceptionHandler가 응답한다
		return MemberResponse.from(memberRepository.save(Member.signUp(email, passwordHash, request.name())));
	}

	@Transactional
	public MemberResponse approve(Long id) {
		Member member = getForUpdate(id);
		member.approve();
		return MemberResponse.from(member);
	}

	@Transactional
	public MemberResponse reject(Long id) {
		Member member = getForUpdate(id);
		member.reject();
		return MemberResponse.from(member);
	}

	@Transactional
	public MemberResponse grantAdmin(Long id) {
		Member member = getForUpdate(id);
		member.grantAdmin();
		return MemberResponse.from(member);
	}

	@Transactional
	public MemberResponse revokeAdmin(Long id) {
		checkNotLastAdmin(id);
		Member member = getForUpdate(id);
		member.revokeAdmin();
		return MemberResponse.from(member);
	}

	/** 시작하지 않은 예약은 이벤트를 받은 reservation이 같은 트랜잭션에서 취소한다. */
	@Transactional
	public MemberResponse deactivate(Long id) {
		checkNotLastAdmin(id);
		Member member = getForUpdate(id);
		member.deactivate();
		eventPublisher.publishEvent(new MemberDeactivatedEvent(id));
		return MemberResponse.from(member);
	}

	/** 임시 비밀번호는 저장하지 않으므로 이 응답에서만 볼 수 있다. */
	@Transactional
	public TemporaryPasswordResponse issueTemporaryPassword(Long id) {
		String temporaryPassword = generateTemporaryPassword();
		String passwordHash = encode(temporaryPassword);
		getForUpdate(id).issueTemporaryPassword(passwordHash);
		return new TemporaryPasswordResponse(temporaryPassword);
	}

	@Transactional
	public void changePassword(Long id, PasswordChangeRequest request) {
		Member member = getForUpdate(id);
		if (!passwordEncoder.matches(request.currentPassword(), member.getPasswordHash())) {
			throw new BusinessException(ErrorCode.WRONG_PASSWORD);
		}
		member.changePassword(encode(request.newPassword()));
	}

	@Transactional(readOnly = true)
	public MemberResponse getMe(Long id) {
		return MemberResponse.from(getMember(id));
	}

	/** 다른 도메인의 service가 같은 트랜잭션 안에서 쓴다. */
	@Transactional(readOnly = true)
	public Member getMember(Long id) {
		return memberRepository.findById(id)
				.orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
	}

	/** 예약을 저장할 때까지 계정이 비활성화되지 않게 잠근다.*/
	@Transactional
	public Member getMemberForReservation(Long id) {
		return memberRepository.findByIdForShare(id)
			.filter(member -> member.getStatus() == MemberStatus.APPROVED)
			.orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_DEACTIVATED));
	}

	private void checkNotLastAdmin(Long id) {
		// 잠근 목록에 다른 관리자가 있어야만 통과한다. 기다리는 사이 관리자가 바뀌어 목록이 비어도 막는다
		if (memberRepository.findAdminsForUpdate().stream().allMatch(admin -> admin.getId().equals(id))) {
			throw new BusinessException(ErrorCode.LAST_ADMIN);
		}
	}

	private Member getForUpdate(Long id) {
		return memberRepository.findByIdForUpdate(id)
			.orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
	}

	@Transactional
	public void createFirstAdminIfNone(String email, String password) {
		if (!memberRepository.existsByRole(MemberRole.ADMIN)) {
			memberRepository.save(Member.firstAdmin(Member.normalizeEmail(email), encode(password)));
		}
	}

	@Transactional(readOnly = true)
	public List<MemberResponse> findByStatus(MemberStatus status) {
		return memberRepository.findByStatusOrderByCreatedAt(status)
				.stream()
				.map(MemberResponse::from)
				.toList();
	}

	private static String generateTemporaryPassword() {
		return new SecureRandom().ints(TEMPORARY_PASSWORD_LENGTH, 0, TEMPORARY_PASSWORD_CHARACTERS.length())
			.mapToObj(index -> String.valueOf(TEMPORARY_PASSWORD_CHARACTERS.charAt(index)))
			.collect(Collectors.joining());
	}

	private String encode(String password) {
		// BCrypt는 72바이트까지만 쓰므로 글자 수가 아니라 바이트로 확인한다
		if (password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
			throw new BusinessException(ErrorCode.PASSWORD_TOO_LONG);
		}
		return passwordEncoder.encode(password);
	}

}
