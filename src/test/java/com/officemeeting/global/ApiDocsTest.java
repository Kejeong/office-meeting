package com.officemeeting.global;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.stream.Collectors;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.officemeeting.support.ApiTest;

class ApiDocsTest extends ApiTest {

	@Test
	@DisplayName("로그인하지 않아도 API 명세와 Swagger 화면을 볼 수 있다")
	void docsArePublic() {
		client.get().uri("/v3/api-docs").exchange().expectStatus().isOk().expectBody()
			.jsonPath("$.paths['/api/members'].post").exists()
			.jsonPath("$.paths['/api/auth/login'].post").exists()
			.jsonPath("$.paths['/api/admin/members/{id}/approve'].post").exists();
		client.get().uri("/swagger-ui/index.html").exchange().expectStatus().isOk();
	}

	@Test
	@DisplayName("명세에서 토큰이 필요한 API와 필요 없는 API가 구분된다")
	void docsShowWhichApiNeedsToken() {
		client.get().uri("/v3/api-docs").exchange().expectBody()
			.jsonPath("$.components.securitySchemes.token.scheme").isEqualTo("bearer")
			.jsonPath("$.security[0].token").exists()
			.jsonPath("$.paths['/api/members'].post.security").isEmpty()
			.jsonPath("$.paths['/api/auth/login'].post.security").isEmpty();
	}

	@Test
	@DisplayName("명세의 오류 응답에 오류 종류(code)와 이유가 적혀 있다")
	void docsDescribeErrorFormat() {
		String error = "$.paths['/api/members'].post.responses['409'].content['application/problem+json'].schema";

		client.get().uri("/v3/api-docs").exchange().expectBody()
			.jsonPath(error + ".type").isEqualTo("object")
			.jsonPath(error + ".properties.detail").exists()
			.jsonPath(error + ".properties.errors").exists()
			.jsonPath(error + ".properties.code.enum[?(@ == 'DUPLICATE_EMAIL')]").exists();
	}

	@Test
	@DisplayName("공통 오류는 필요한 API에만 붙고, API마다 적은 업무 오류와 성공 응답이 함께 보인다")
	void docsCombineCommonAndBusinessErrors() {
		assertThat(responses("/api/members", "post")).containsOnlyKeys("201", "400", "409");
		assertThat(responses("/api/members", "post").get("201")).contains("MemberResponse");
		assertThat(responses("/api/members", "post").get("400")).contains("NOT_COMPANY_EMAIL", "PASSWORD_TOO_LONG",
				"INVALID_INPUT", "INVALID_REQUEST");

		assertThat(responses("/api/auth/login", "post")).containsOnlyKeys("200", "400", "401", "403");
		assertThat(responses("/api/auth/login", "post").get("200")).contains("LoginResponse");
		assertThat(responses("/api/auth/login", "post").get("401")).contains("LOGIN_FAILED: ")
			.doesNotContain("LOGIN_REQUIRED: ");
		assertThat(responses("/api/auth/login", "post").get("403")).contains("MEMBER_PENDING: ")
			.doesNotContain("ACCESS_DENIED: ");

		assertThat(responses("/api/places/{id}", "get")).containsOnlyKeys("200", "401", "404");
		assertThat(responses("/api/places/{id}", "get").get("200")).contains("PlaceResponse");
		assertThat(responses("/api/places/{id}", "get").get("401")).contains("LOGIN_REQUIRED: ");

		assertThat(responses("/api/admin/members", "get")).containsOnlyKeys("200", "400", "401", "403");
		assertThat(responses("/api/admin/members", "get").get("403")).contains("ACCESS_DENIED: ");
		assertThat(responses("/api/admin/members/{id}/approve", "post")).containsOnlyKeys("200", "400", "401", "403",
				"404", "409");
	}

	/** 상태 코드별 응답 명세 */
	private Map<String, String> responses(String path, String method) {
		String docs = client.get().uri("/v3/api-docs").exchange().expectBody(String.class).returnResult()
			.getResponseBody();
		Map<String, Object> responses = JsonPath.read(docs, "$.paths['" + path + "']." + method + ".responses");
		return responses.entrySet().stream()
			.collect(Collectors.toMap(Map.Entry::getKey, response -> response.getValue().toString()));
	}

}
