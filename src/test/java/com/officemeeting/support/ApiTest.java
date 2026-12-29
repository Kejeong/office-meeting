package com.officemeeting.support;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.officemeeting.member.dto.LoginResponse;
import com.officemeeting.member.dto.MemberResponse;

/** 실제로 켜진 서버에 HTTP로 요청하는 테스트의 공통 부분. 테스트마다 새 이메일을 써서 서로 영향을 주지 않는다. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
public abstract class ApiTest {

	protected static final String PASSWORD = "password-1234";

	/** src/test/resources/config/application.yaml의 첫 관리자 */
	protected static final String ADMIN_EMAIL = "admin@officemeeting.example";

	protected static final String ADMIN_PASSWORD = "test-admin-password";

	@LocalServerPort
	private int port;

	protected RestTestClient client;

	@BeforeEach
	void setUpClient() {
		client = RestTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
	}

	protected static String newEmail() {
		return "user-" + UUID.randomUUID() + "@officemeeting.example";
	}

	protected RestTestClient.ResponseSpec signUp(String email, String password, String name) {
		return post("/api/members", Map.of("email", email, "password", password, "name", name));
	}

	/** 모든 스레드가 준비된 뒤 한꺼번에 요청을 보내고 결과를 모은다. */
	protected static <T> List<T> inParallel(List<Supplier<T>> requests) {
		CyclicBarrier start = new CyclicBarrier(requests.size());
		try (ExecutorService executor = Executors.newFixedThreadPool(requests.size())) {
			List<CompletableFuture<T>> futures = requests.stream()
				.map(request -> CompletableFuture.supplyAsync(() -> {
					await(start);
					return request.get();
				}, executor)).toList();
			return futures.stream().map(CompletableFuture::join).toList();
		}
	}

	private static void await(CyclicBarrier start) {
		try {
			start.await(10, TimeUnit.SECONDS);
		}
		catch (Exception exception) {
			throw new IllegalStateException("동시에 출발하지 못했습니다.", exception);
		}
	}

	/** 오류 응답의 상태와 code를 함께 확인한다. 프론트가 code로 오류를 구분하기 때문이다. */
	protected static void expectError(RestTestClient.ResponseSpec response, int status, String code) {
		response.expectStatus().isEqualTo(status).expectBody()
			.jsonPath("$.code").isEqualTo(code)
			.jsonPath("$.detail").isNotEmpty();
	}

	protected static int statusOf(RestTestClient.ResponseSpec response) {
		return response.returnResult().getStatus().value();
	}

	protected RestTestClient.ResponseSpec login(String email, String password) {
		return post("/api/auth/login", Map.of("email", email, "password", password));
	}

	protected String loginToken(String email, String password) {
		return login(email, password).expectStatus().isOk().expectBody(LoginResponse.class).returnResult()
			.getResponseBody().accessToken();
	}

	protected String adminToken() {
		return loginToken(ADMIN_EMAIL, ADMIN_PASSWORD);
	}

	/** 가입하고 승인받은 구성원의 토큰 */
	protected String memberToken() {
		return memberToken("김구성");
	}

	protected String memberToken(String name) {
		String email = newEmail();
		Long id = signUp(email, PASSWORD, name).expectBody(MemberResponse.class).returnResult().getResponseBody().id();
		postWithToken("/api/admin/members/" + id + "/approve", adminToken()).expectStatus().isOk();
		return loginToken(email, PASSWORD);
	}

	protected RestTestClient.ResponseSpec get(String path, String token) {
		return client.get().uri(path).headers(headers -> headers.setBearerAuth(token)).exchange();
	}

	protected RestTestClient.ResponseSpec postWithToken(String path, String token) {
		return client.post().uri(path).headers(headers -> headers.setBearerAuth(token)).exchange();
	}

	protected RestTestClient.ResponseSpec postWithToken(String path, Object body, String token) {
		return client.post().uri(path).headers(headers -> headers.setBearerAuth(token))
			.contentType(MediaType.APPLICATION_JSON).body(body).exchange();
	}

	protected RestTestClient.ResponseSpec post(String path, Object body) {
		return client.post().uri(path).contentType(MediaType.APPLICATION_JSON).body(body).exchange();
	}

}
