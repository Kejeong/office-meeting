package com.officemeeting.reservation.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectRequest(
		@Schema(example = "행사 준비로 사용할 수 없습니다.") @NotBlank(message = "거절 사유를 입력해 주세요.")
		@Size(max = 500, message = "거절 사유는 500자까지 쓸 수 있습니다.") String reason) {

}
