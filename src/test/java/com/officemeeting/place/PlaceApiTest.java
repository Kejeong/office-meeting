package com.officemeeting.place;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.json.JsonCompareMode;

import com.officemeeting.place.dto.PlaceResponse;
import com.officemeeting.support.ApiTest;

class PlaceApiTest extends ApiTest {

	private String member;

	@BeforeEach
	void logIn() {
		member = memberToken();
	}

	@Test
	@DisplayName("목록의 장소 정보가 제공받은 JSON과 같다")
	void listMatchesProvidedJson() throws IOException {
		// 이슈 #4의 원본에서 비어 있던 RM-301의 운영 시간만 00:00~24:00으로 바꾼 파일
		String provided = new ClassPathResource("place/places.json").getContentAsString(StandardCharsets.UTF_8);

		get("/api/places", member).expectStatus().isOk().expectBody().json(provided, JsonCompareMode.LENIENT);
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = {
			"building=본관                                       | RM-101 RM-102 RM-201 RM-202",
			"minCapacity=8                                       | RM-102 RM-202 RM-301",
			"amenities=MONITOR&amenities=WHITEBOARD              | RM-101 RM-202",
			"building=본관&minCapacity=8&amenities=MONITOR       | RM-202",
			"building=별관&amenities=WHITEBOARD                  | ''",
			"amenities=MONITOR&amenities=                        | RM-101 RM-202 RM-301",
			"building=&minCapacity=&amenities=                   | RM-101 RM-102 RM-201 RM-202 RM-301" })
	@DisplayName("건물, 최소 인원, 장비 조건에 모두 맞는 장소만 나오고, 비운 조건은 쓰지 않는다")
	void search(String conditions, String expectedIds) {
		PlaceResponse[] places = get("/api/places?" + conditions, member).expectStatus().isOk()
			.expectBody(PlaceResponse[].class).returnResult().getResponseBody();

		assertThat(Arrays.stream(places).map(PlaceResponse::id).collect(Collectors.joining(" ")))
			.isEqualTo(expectedIds);
	}

	@Test
	@DisplayName("없는 장비나 숫자가 아닌 인원으로 찾으면 400을 받는다")
	void invalidConditions() {
		expectError(get("/api/places?amenities=SOFA", member), 400, "INVALID_REQUEST");
		expectError(get("/api/places?minCapacity=many", member), 400, "INVALID_REQUEST");
	}

	@Test
	@DisplayName("상세 정보를 볼 수 있고, 점검 중인 장소도 상태와 이유가 보인다")
	void detail() {
		get("/api/places/RM-202", member).expectStatus().isOk().expectBody()
			.jsonPath("$.name").isEqualTo("아테나")
			.jsonPath("$.status").isEqualTo("MAINTENANCE")
			.jsonPath("$.note").isEqualTo("음향 장비 교체 작업 중")
			.jsonPath("$.operatingHours.start").isEqualTo("09:00")
			.jsonPath("$.operatingHours.end").isEqualTo("19:00");
	}

	@Test
	@DisplayName("없는 장소를 조회하면 404를 받는다")
	void unknownPlace() {
		expectError(get("/api/places/RM-999", member), 404, "PLACE_NOT_FOUND");
	}

	@Test
	@DisplayName("로그인하지 않으면 장소를 볼 수 없다")
	void loginRequired() {
		expectError(client.get().uri("/api/places").exchange(), 401, "LOGIN_REQUIRED");
		expectError(client.get().uri("/api/places/RM-101").exchange(), 401, "LOGIN_REQUIRED");
	}

}
