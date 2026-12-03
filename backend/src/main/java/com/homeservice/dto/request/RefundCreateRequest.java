package com.homeservice.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 发起退款请求。 */
public record RefundCreateRequest(
        @NotNull(message = "退款金额不能为空")
        @Min(value = 1, message = "退款金额必须大于 0")
        Long amountFen,

        @NotBlank(message = "退款原因不能为空")
        @Size(max = 200, message = "退款原因长度不能超过 200")
        String reason
) {
}
