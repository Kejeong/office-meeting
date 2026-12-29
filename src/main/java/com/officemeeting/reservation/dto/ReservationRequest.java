package com.officemeeting.reservation.dto;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ReservationRequest(
		@Schema(example = "RM-101") @NotBlank(message = "장소를 골라 주세요.") String placeId,
		@NotNull(message = "날짜를 입력해 주세요.") LocalDate date,
		@Schema(example = "10:00") @NotNull(message = "시작 시각을 입력해 주세요.")
		@Pattern(regexp = HALF_HOUR, message = HALF_HOUR_MESSAGE) String startTime,
		@Schema(example = "11:00") @NotNull(message = "종료 시각을 입력해 주세요.")
		@Pattern(regexp = HALF_HOUR, message = HALF_HOUR_MESSAGE) String endTime,
		@Schema(example = "주간 회의") @NotBlank(message = "회의 제목을 입력해 주세요.")
		@Size(max = 100, message = "회의 제목은 100자까지 쓸 수 있습니다.") String title,
		@Size(max = 1000, message = "설명은 1000자까지 쓸 수 있습니다.") String description) {

	private static final String HALF_HOUR = "([01][0-9]|2[0-3]):[03]0|24:00";

	private static final String HALF_HOUR_MESSAGE = "30분 단위로 입력해 주세요. 예: 09:00, 09:30, 24:00";

}
