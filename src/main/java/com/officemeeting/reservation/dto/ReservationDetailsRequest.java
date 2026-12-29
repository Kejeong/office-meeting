package com.officemeeting.reservation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReservationDetailsRequest(
		@NotBlank(message = "회의 제목을 입력해 주세요.")
		@Size(max = 100, message = "회의 제목은 100자까지 쓸 수 있습니다.") String title,
		@Size(max = 1000, message = "설명은 1000자까지 쓸 수 있습니다.") String description) {

}
