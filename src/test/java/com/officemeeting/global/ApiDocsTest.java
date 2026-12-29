package com.officemeeting.global;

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
	@DisplayName("명세의 오류 응답은 실제 오류 형식과 같고, 입력값 오류(400)가 모든 API에 적혀 있다")
	void docsDescribeErrorFormat() {
		String error = "$.paths['/api/members'].post.responses['400'].content['application/problem+json'].schema";

		client.get().uri("/v3/api-docs").exchange().expectBody()
			.jsonPath(error + ".type").isEqualTo("object")
			.jsonPath(error + ".properties.detail").exists()
			.jsonPath(error + ".properties.errors").exists()
			.jsonPath(error + ".properties.code.enum[?(@ == 'DUPLICATE_EMAIL')]").exists()
			.jsonPath("$.paths['/api/auth/login'].post.responses['400']").exists()
			.jsonPath("$.paths['/api/admin/members'].get.responses['400']").exists()
			.jsonPath("$.paths['/api/admin/members/{id}/approve'].post.responses['400']").exists()
			.jsonPath("$.paths['/api/admin/members/{id}/reject'].post.responses['400']").exists();
	}

}
