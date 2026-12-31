package com.officemeeting.member.service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.officemeeting.global.exception.BusinessException;
import com.officemeeting.global.exception.ErrorCode;
import com.officemeeting.member.dto.MemberResponse;
import com.officemeeting.member.dto.SignUpRequest;
import com.officemeeting.member.entity.Member;
import com.officemeeting.member.entity.MemberRole;
import com.officemeeting.member.entity.MemberStatus;
import com.officemeeting.member.repository.MemberRepository;

@Service
public class MemberService {

	private static final int BCRYPT_MAX_BYTES = 72;

	private final MemberRepository memberRepository;

	private final PasswordEncoder passwordEncoder;

	private final String emailDomain;

	public MemberService(MemberRepository memberRepository, PasswordEncoder passwordEncoder,
			@Value("${app.member.email-domain}") String emailDomain) {
		this.memberRepository = memberRepository;
		this.passwordEncoder = passwordEncoder;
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

	/** 다른 도메인의 service가 같은 트랜잭션 안에서 쓴다. */
	@Transactional(readOnly = true)
	public Member getMember(Long id) {
		return memberRepository.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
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

	private String encode(String password) {
		// BCrypt는 72바이트까지만 쓰므로 글자 수가 아니라 바이트로 확인한다
		if (password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
			throw new BusinessException(ErrorCode.PASSWORD_TOO_LONG);
		}
		return passwordEncoder.encode(password);
	}

}
