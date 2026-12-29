package com.officemeeting.global.config;

import java.util.Arrays;
import java.util.Set;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

import com.officemeeting.global.exception.ErrorCode;

/** API 명세서. 앱을 켜고 /swagger-ui/index.html에서 본다. */
@Configuration
public class OpenApiConfig {

	private static final String TOKEN = "token";

	@Bean
	OpenAPI openApi() {
		return new OpenAPI()
			.info(new Info().title("회의실 예약 시스템 API").version("v1")
				.description("로그인 API로 받은 accessToken을 오른쪽 위 Authorize에 넣으면 자물쇠가 있는 API를 호출할 수 있습니다. "
						+ "자물쇠가 없는 API에는 토큰을 보내지 않습니다. 만료된 토큰을 함께 보내면 LOGIN_REQUIRED로 거절됩니다."))
			.components(new Components().addSecuritySchemes(TOKEN,
					new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
			.addSecurityItem(new SecurityRequirement().addList(TOKEN));
	}

	/** 컨트롤러에 오류만 적으면 springdoc이 성공 응답을 빼므로 다시 넣는다. */
	@Bean
	OperationCustomizer successResponse() {
		return (operation, method) -> {
			ApiResponses responses = operation.getResponses();
			if (responses.keySet().stream().noneMatch(status -> status.startsWith("2"))) {
				ResponseStatus status = method.getMethodAnnotation(ResponseStatus.class);
				HttpStatus success = status == null ? HttpStatus.OK : status.code();
				// 형식을 따로 정하지 않은 오류 응답에는 springdoc이 메서드의 반환 형식을 넣어 둔다. 그래서 @ApiResponse에는 content를 적지 않는다
				Content returnType = responses.values().iterator().next().getContent();
				responses.addApiResponse(String.valueOf(success.value()),
						new ApiResponse().description(success.getReasonPhrase()).content(returnType));
			}
			return operation;
		};
	}

	/** 컨트롤러에는 그 API만의 업무 오류를 적고, 여러 API에 공통인 오류와 오류 형식은 여기서 붙인다. */
	@Bean
	OpenApiCustomizer errorResponses() {
		Content errorFormat = errorFormat();
		return openApi -> openApi.getPaths().forEach((path, item) -> item.readOperations().forEach(operation -> {
			if (operation.getRequestBody() != null) {
				addError(operation, ErrorCode.INVALID_INPUT);
			}
			if (operation.getRequestBody() != null || hasConvertedParameter(operation)) {
				addError(operation, ErrorCode.INVALID_REQUEST);
			}
			if (operation.getSecurity() == null) { // @SecurityRequirements가 없으면 토큰이 필요한 API다
				addError(operation, ErrorCode.LOGIN_REQUIRED);
			}
			if (path.startsWith("/api/admin/")) {
				addError(operation, ErrorCode.ACCESS_DENIED);
			}
			operation.getResponses().forEach((status, response) -> {
				if (status.startsWith("4")) {
					response.setContent(errorFormat);
				}
			});
		}));
	}

	/** 문자열 경로값은 형식이 틀릴 수 없으므로 뺀다. */
	private static boolean hasConvertedParameter(Operation operation) {
		return operation.getParameters() != null
				&& operation.getParameters().stream().anyMatch(parameter -> !isPlainPathString(parameter));
	}

	private static boolean isPlainPathString(Parameter parameter) {
		return parameter.getIn().equals("path") && Set.of("string").equals(parameter.getSchema().getTypes())
				&& parameter.getSchema().getEnum() == null;
	}

	private static void addError(Operation operation, ErrorCode errorCode) {
		String description = errorCode + ": " + errorCode.getMessage();
		ApiResponse response = operation.getResponses()
			.computeIfAbsent(String.valueOf(errorCode.getStatus().value()), status -> new ApiResponse());
		response.setDescription(
				response.getDescription() == null ? description : response.getDescription() + " / " + description);
	}

	/** GlobalExceptionHandler가 만드는 오류 응답의 형식 */
	private static Content errorFormat() {
		Schema<?> error = new ObjectSchema()
			.addProperty("status", new IntegerSchema())
			.addProperty("title", new StringSchema())
			.addProperty("code", new StringSchema()._enum(Arrays.stream(ErrorCode.values()).map(Enum::name).toList())
				.description("오류의 종류. 화면에서는 문구가 아니라 이 값으로 구분한다"))
			.addProperty("detail", new StringSchema().description("사용자에게 보여줄 오류 이유"))
			.addProperty("errors", new ObjectSchema().additionalProperties(new StringSchema())
				.description("항목별 오류 이유. 입력값 검사에서 걸렸을 때만 있다"));
		return new Content().addMediaType("application/problem+json", new MediaType().schema(error));
	}

}
