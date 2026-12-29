package com.officemeeting.member;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.officemeeting.support.ApiTest;

class SignUpApiTest extends ApiTest {

	@Test
	@DisplayName("회사 이메일로 가입하면 승인 대기 상태가 되고, 응답에 비밀번호가 없다")
	void signUpWithCompanyEmail() {
		String email = newEmail();

		signUp(email, PASSWORD, "김구성").expectStatus().isCreated().expectBody(String.class).value(body -> {
			assertThat(body).contains(email, "김구성", "PENDING", "MEMBER");
			assertThat(body).doesNotContainIgnoringCase("password").doesNotContain(PASSWORD, "$2a$");
		});
	}

	@ParameterizedTest
	@ValueSource(strings = { "user@gmail.com", "user@officemeeting.example.com", "user@sub.officemeeting.example",
			"user@fakeofficemeeting.example" })
	@DisplayName("회사 이메일이 아니면 가입할 수 없다")
	void rejectOtherDomains(String email) {
		expectError(signUp(email, PASSWORD, "김구성"), 400, "NOT_COMPANY_EMAIL");
	}

	@Test
	@DisplayName("비밀번호가 8자보다 짧으면 가입할 수 없고, 8자면 가입할 수 있다")
	void passwordLength() {
		signUp(newEmail(), "1234567", "김구성").expectStatus().isBadRequest().expectBody()
			.jsonPath("$.code").isEqualTo("INVALID_INPUT")
			.jsonPath("$.errors.password").exists();
		signUp(newEmail(), "12345678", "김구성").expectStatus().isCreated();
	}

	@Test
	@DisplayName("BCrypt가 다룰 수 있는 72바이트를 넘는 비밀번호는 잘라 쓰지 않고 거절한다")
	void passwordTooLongForBcrypt() {
		signUp(newEmail(), "가".repeat(24), "김구성").expectStatus().isCreated();
		expectError(signUp(newEmail(), "가".repeat(25), "김구성"), 400, "PASSWORD_TOO_LONG");
	}

	@Test
	@DisplayName("이메일 형식이 아니면 가입할 수 없다")
	void invalidEmailFormat() {
		expectError(signUp("officemeeting.example", PASSWORD, "김구성"), 400, "INVALID_INPUT");
	}

	@Test
	@DisplayName("이름이 비어 있거나 필수 값이 없으면 가입할 수 없다")
	void requiredFields() {
		signUp(newEmail(), PASSWORD, " ").expectStatus().isBadRequest().expectBody()
			.jsonPath("$.code").isEqualTo("INVALID_INPUT")
			.jsonPath("$.errors.name").exists();
		post("/api/members", Map.of("email", newEmail())).expectStatus().isBadRequest().expectBody()
			.jsonPath("$.code").isEqualTo("INVALID_INPUT")
			.jsonPath("$.errors.password").exists()
			.jsonPath("$.errors.name").exists();
	}

	@Test
	@DisplayName("같은 이메일로 동시에 가입하면 하나만 접수된다")
	void concurrentSignUp() {
		String email = newEmail();

		List<String> results = inParallel(Collections.nCopies(5, () -> {
			var result = signUp(email, PASSWORD, "김구성").expectBody(Map.class).returnResult();
			return result.getStatus().value() + " " + result.getResponseBody().get("code");
		}));

		String duplicate = "409 DUPLICATE_EMAIL";
		assertThat(results).containsExactlyInAnyOrder("201 null", duplicate, duplicate, duplicate, duplicate);
	}

	@Test
	@DisplayName("이미 가입한 이메일은 대소문자가 달라도 다시 가입할 수 없다")
	void duplicateEmail() {
		String email = newEmail();
		signUp(email, PASSWORD, "김구성").expectStatus().isCreated();

		expectError(signUp(email.toUpperCase(Locale.ROOT), PASSWORD, "이구성"), 409, "DUPLICATE_EMAIL");
	}

}
