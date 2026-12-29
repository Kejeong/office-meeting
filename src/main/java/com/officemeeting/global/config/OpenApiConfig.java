package com.officemeeting.global.config;

import java.util.Arrays;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.officemeeting.global.exception.ErrorCode;

/** API 명세서. 앱을 켜고 /swagger-ui/index.html에서 본다. */
@Configuration
public class OpenApiConfig {

	private static final String TOKEN = "token";

	@Bean
	OpenAPI openApi() {
		return new OpenAPI()
			.info(new Info().title("회의실 예약 시스템 API").version("v1")
				.description("로그인 API로 받은 accessToken을 오른쪽 위 Authorize에 넣으면 자물쇠가 있는 API를 호출할 수 있습니다."))
			.components(new Components().addSecuritySchemes(TOKEN,
					new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
			.addSecurityItem(new SecurityRequirement().addList(TOKEN));
	}

	/** 오류 응답은 모두 GlobalExceptionHandler의 형식이므로, 명세의 형식도 한곳에서 맞춘다. */
	@Bean
	OpenApiCustomizer errorResponseFormat() {
		Schema<?> error = new ObjectSchema()
			.addProperty("status", new IntegerSchema())
			.addProperty("title", new StringSchema())
			.addProperty("code", new StringSchema()._enum(Arrays.stream(ErrorCode.values()).map(Enum::name).toList())
				.description("오류의 종류. 화면에서는 문구가 아니라 이 값으로 구분한다"))
			.addProperty("detail", new StringSchema().description("사용자에게 보여줄 오류 이유"))
			.addProperty("errors", new ObjectSchema().additionalProperties(new StringSchema())
				.description("항목별 오류 이유. 입력값 검사에서 걸렸을 때만 있다"));
		Content content = new Content().addMediaType("application/problem+json", new MediaType().schema(error));

		return openApi -> openApi.getPaths().values().stream()
			.flatMap(path -> path.readOperations().stream())
			.flatMap(operation -> operation.getResponses().entrySet().stream())
			.filter(response -> response.getKey().startsWith("4"))
			.forEach(response -> response.getValue().setContent(content));
	}

}
